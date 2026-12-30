//! JNI for `TinyAsr.kt`. It only moves sound and text; all the recognition is in `tinyasr`.
//! One `Engine` per process, and one thread at a time (Kotlin confines it to a single thread).
use jni::JNIEnv;
use jni::objects::{JFloatArray, JObject, JString};
use jni::sys::{jboolean, jfloat, jint, jlong, jstring};
use std::path::PathBuf;
use tinyasr::{Models, Transcription};

fn fail(env: &mut JNIEnv, reason: &str) {
    let _ = env.throw_new("java/lang/IllegalStateException", reason);
}

fn text(env: &mut JNIEnv, value: &JString) -> String {
    env.get_string(value).map(Into::into).unwrap_or_default()
}

/// The two pointers that Kotlin holds. 0 means "nothing there".
unsafe fn models<'a>(handle: jlong) -> &'a mut Models {
    unsafe { &mut *(handle as *mut Models) }
}
unsafe fn recording<'a>(handle: jlong) -> &'a mut Transcription<'static> {
    unsafe { &mut *(handle as *mut Transcription<'static>) }
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_hypergrapher_zweisam_asr_TinyAsr_load(
    mut env: JNIEnv, _this: JObject, model: JString, voice: JString, paragraphs: JString, threads: jint,
) -> jlong {
    let (model, voice) = (text(&mut env, &model), text(&mut env, &voice));
    let paragraphs = PathBuf::from(text(&mut env, &paragraphs));
    let loaded = Models::load_file(model, voice).and_then(|mut m| {
        m.set_para_file(Some(&paragraphs))?;
        m.set_threads(threads.max(1) as usize);
        Ok(m)
    });
    match loaded {
        Ok(m) => Box::into_raw(Box::new(m)) as jlong,
        Err(reason) => {
            fail(&mut env, reason);
            0
        }
    }
}

/// How many threads share the work. Only while no recording is open.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_hypergrapher_zweisam_asr_TinyAsr_setThreads(
    _env: JNIEnv, _this: JObject, models_: jlong, threads: jint,
) {
    unsafe { models(models_) }.set_threads(threads.max(1) as usize);
}

/// Keeps the calling thread, and the threads it starts from now on, on the phone's fast cores.
/// `on = false` allows all of them again. Gives back how many cores that is, 0 if nothing changed.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_hypergrapher_zweisam_asr_TinyAsr_useFastCores(
    _env: JNIEnv, _this: JObject, on: jboolean,
) -> jint {
    let speed = |core: usize, file: &str| {
        let path = format!("/sys/devices/system/cpu/cpu{core}/{file}");
        std::fs::read_to_string(path).ok().and_then(|s| s.trim().parse::<u64>().ok())
    };
    let cores = (0..64).take_while(|c| std::path::Path::new(&format!("/sys/devices/system/cpu/cpu{c}")).exists()).count();
    // `cpu_capacity` is missing on old kernels such as Android 8's, the highest clock is there on both.
    let of = |file: &str| (0..cores).map(|c| speed(c, file).unwrap_or(0)).collect::<Vec<_>>();
    let mut speeds = of("cpu_capacity");
    if speeds.iter().all(|&s| s == 0) {
        speeds = of("cpufreq/cpuinfo_max_freq");
    }
    let best = speeds.iter().copied().max().unwrap_or(0);
    if best == 0 {
        return 0;
    }
    let mut count = 0;
    unsafe {
        let mut set: libc::cpu_set_t = std::mem::zeroed();
        for (core, &speed) in speeds.iter().enumerate() {
            if on == 0 || speed * 10 >= best * 9 {
                libc::CPU_SET(core, &mut set);
                count += 1;
            }
        }
        if libc::sched_setaffinity(0, size_of::<libc::cpu_set_t>(), &set) == 0 { count } else { 0 }
    }
}

/// `names` is one text with commas. Empty: a plain, faster search.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_hypergrapher_zweisam_asr_TinyAsr_start(
    mut env: JNIEnv, _this: JObject, models_: jlong, lang: JString, names: JString,
) -> jlong {
    let (lang, names) = (text(&mut env, &lang), text(&mut env, &names));
    let beam = if names.is_empty() { 1 } else { 4 };
    match Transcription::new(unsafe { models(models_) }, &lang, beam) {
        Ok(mut t) => {
            // 2.0 is the weight that the C library gives to a title, 3.0 is the web app's own value.
            t.set_context(&[(&names, 2.0)], 3.0);
            Box::into_raw(Box::new(t)) as jlong
        }
        Err(reason) => {
            fail(&mut env, &reason);
            0
        }
    }
}

/// 16 kHz mono. Writes down whatever is ready and gives it back, or null.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_hypergrapher_zweisam_asr_TinyAsr_push(
    mut env: JNIEnv, _this: JObject, handle: jlong, pcm: JFloatArray, count: jint,
) -> jstring {
    let mut sound = vec![0f32; count.max(0) as usize];
    if env.get_float_array_region(&pcm, 0, &mut sound).is_err() {
        return std::ptr::null_mut(); // Kotlin sees the exception that Java made
    }
    let t = unsafe { recording(handle) };
    t.push(&sound);
    drain(&mut env, t)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_hypergrapher_zweisam_asr_TinyAsr_finish(
    mut env: JNIEnv, _this: JObject, handle: jlong,
) -> jstring {
    let t = unsafe { recording(handle) };
    t.finish();
    drain(&mut env, t)
}

/// Words joined as in `joinWords` of the web app. A leading space means "new word".
fn drain(env: &mut JNIEnv, t: &mut Transcription) -> jstring {
    let mut out = String::new();
    while let Some(words) = Iterator::next(t) {
        for word in words {
            if !word.join && !out.ends_with('\n') {
                out.push(' ');
            }
            out.push_str(&word.text);
        }
    }
    if out.is_empty() {
        return std::ptr::null_mut();
    }
    env.new_string(out).map_or(std::ptr::null_mut(), |s| s.into_raw())
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_hypergrapher_zweisam_asr_TinyAsr_position(
    _env: JNIEnv, _this: JObject, handle: jlong,
) -> jfloat {
    let t: &Transcription = unsafe { recording(handle) };
    t.position()
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_hypergrapher_zweisam_asr_TinyAsr_end(_env: JNIEnv, _this: JObject, handle: jlong) {
    if handle != 0 {
        drop(unsafe { Box::from_raw(handle as *mut Transcription<'static>) });
    }
}

/// Only after every recording has ended.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_hypergrapher_zweisam_asr_TinyAsr_unload(_env: JNIEnv, _this: JObject, handle: jlong) {
    if handle != 0 {
        drop(unsafe { Box::from_raw(handle as *mut Models) });
    }
}
