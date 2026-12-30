// The Android screens that differ from the web mockups. `node docs/mockups/src/build.mjs` writes ../android.html
import { I } from "../web/src/screens.mjs";

// The logo as it is in the web app today. The web mockups show an older drawing.
export const logo = (h = 34) => `<svg width="${Math.round((h * 46) / 38)}" height="${h}" viewBox="2 2 46 38" stroke-width="2" stroke-linejoin="round" aria-hidden="true"><path d="M10.8 28.3A13 13 0 1 1 19 29.9L10 35z" fill="#0b6e79" stroke="#0b6e79"/><path d="M39.2 31.3A13 13 0 1 0 31 32.9L40 38z" fill="#bf3c2c" stroke="#bf3c2c" opacity=".88"/></svg>`;
const eye = `<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/></svg>`;
const status = (cls = "") => `<div class="bar-top ${cls}" aria-hidden="true"><span>08:41</span>LTE&nbsp; 76%</div>`;
const btn = (k, t) => `<button type="button" class="btn ${k}">${t}</button>`;
const app = (inner, top = "") => `<div class="app burak" lang="tr">${status(top)}${inner}</div>`;
const head = `<header class="top">${logo(30)}<h1>Susi<small>Türkçe okuyorsun</small></h1>${btn("icon", I.gear())}</header>`;
const sub = (title, left = I.back(), right = "") => `<header class="top back">${btn("icon", left)}<h1>${title}</h1>${right}</header>`;
const talk = [
  ["b", "Günaydın! İyi uyudun mu?", "Guten Morgen! Hast du gut geschlafen?", "08:12", 0, 1],
  ["s", "Evet, çok iyi. Burada şu an kar yağıyor.", "Ja, sehr gut. Hier schneit es gerade.", "08:20", 1, 0],
  ["s", "Hava aydınlanınca fotoğraf çekerim.", "Ich mach ein Foto, wenn es heller ist.", "08:21", 0, 1],
  ["b", "Ne güzel! Bekliyorum.", "Wie schön! Ich warte.", "08:24", 1, 1],
];
const face = (w, cls = "") => `<span class="face ${cls}" aria-hidden="true">${w === "b" ? "B" : "S"}</span>`;
const bubble = ([w, tr, de, time, voice, last], extra = "") => `<div class="msg${w === "b" ? " mine" : ""}${extra ? " waiting" : ""}"><p class="big">${tr}</p><p class="small" lang="de">${de}</p><p class="meta">${voice ? I.mic(14) : ""}${extra || time}</p>${last ? face(w) : ""}</div>`;
const list = (rows, more = "") => `<main class="list"><p class="day">Bugün</p>${rows.map(r => bubble(r)).join("")}${more}</main>`;
const idle = `<footer class="dock"><div class="row"><button type="button" class="field ph grow" style="text-align:left">Türkçe yaz</button><button type="button" class="mic" aria-label="Konuş">${I.mic(26)}</button></div></footer>`;
const keyboard = `<div class="kb" aria-hidden="true">${["qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç"].map(l => `<div>${[...l].map(c => `<i style="width:25px">${c}</i>`).join("")}</div>`).join("")}<div><i class="sp"></i></div></div>`;
const long = "Günaydın canım! Dün akşam anlatamadım, şimdi uzun uzun anlatayım. Sabah erkenden pazara gittim, portakallar tam mevsiminde, tezgâhlar rengârenkti. Yaşlı bir amca bana üç portakal hediye etti.\n\nSonra nehrin kenarında yürüdüm. Hava o kadar güzeldi ki montumu çıkardım.";
const wave = [18, 40, 66, 34, 80, 100, 58, 30, 72, 92, 46, 24, 60, 84, 38, 20, 52, 76, 44, 22].map(h => `<i style="--h:${h}"></i>`).join("");
const seg = `<div class="seg"><button type="button" aria-pressed="true">Gemma</button><button type="button" aria-pressed="false">DeepL</button></div>`;
const score = (n, ok, odd) => `<div class="score"><div class="row"><b>${n}</b><span>${ok} güzel, ${odd} tuhaf</span></div><div class="bar" style="width:100%"><i style="--w:${Math.round((100 * ok) / (ok + odd))}%"></i></div></div>`;
const toggle = (on, label) => `<span class="switch${on ? "" : " off"}" role="switch" aria-checked="${on}" aria-label="${label}"></span>`;
const settings = (on, scroll = "") => sub("Ayarlar") + `<main class="page"${scroll}>
<div class="rows"><button type="button">${face("b", "row-size")}<b class="grow">Fotoğrafım</b><span class="btn ghost" style="padding:0">Değiştir</span></button></div>
<section class="group"><h2>Mesajlarımı kim çevirsin?</h2><div>${seg}</div></section>
<section class="group"><h2>Hangisi daha iyi çeviriyor?</h2><div class="rows">${score("Gemma", 18, 3)}${score("DeepL", 15, 2)}</div><p class="intro" style="font-size:14px">DeepL hakkı: 1.000.000 karakterin 12.480'i kullanıldı</p></section>
<section class="group"><h2>Görünüm</h2><div><div class="seg"><button type="button" aria-pressed="true">Açık</button><button type="button" aria-pressed="false">Koyu</button></div></div></section>
<div class="rows"><button type="button"><b class="grow">İsimler ve sözler</b>${I.next(20)}</button><div><b class="grow">Yeni mesaj bildirimi</b>${toggle(on, "Yeni mesaj bildirimi")}</div><button type="button"><span class="grow"><b>Konuşma tanıma</b><small>10 saniyelik konuşma 1,9 saniyede yazıldı</small></span><span class="btn ghost" style="padding:0">Hız testi</span></button><div><b class="grow">Sürüm</b><small style="margin-right:8px">0.1.12</small></div></div>
${on ? "" : `<div class="note warn"><p>Bildirimler kapalı. Telefonun ayarlarından açabilirsin.</p></div>${btn("outline wide", "Ayarları aç")}`}
${btn("outline wide", I.out(20) + "Çıkış yap")}</main>`;
const problem = (a, b, acts) => `<footer class="dock up"><div class="note bad"><b>${a}</b><br>${b}</div><div class="row">${acts}</div></footer>`;
const dialog = (icon, text, no, yes) => `<div class="veil" style="align-items:stretch"><div class="sysdlg" role="alertdialog"><div>${icon}<p>${text}</p></div><p><span>${no}</span><span>${yes}</span></p></div></div>`;
const push = `<div class="push"><p class="who">${logo(13)}Zweisam · şimdi</p><b>Yeni mesaj</b></div>`;

// [id, what it shows, html]
export const groups = [
  ["a0", "A0 Foundation and speed check", [
    ["speed", "The first thing the app can do. Only until A4, so plain is fine. Every row is one try with the same Turkish clip. The best row is marked.", app(sub("Hız denemesi", logo(24)) + `<main class="page"><p class="intro">Türkçe konuşma modeli hazır. 10 saniyelik konuşma için geçen süre:</p><div><table class="nums"><tr><th>Çekirdekler</th><th>Hepsi</th><th>Hızlılar</th></tr><tr><td>1</td><td>4,1 sn</td><td>3,8 sn</td></tr><tr><td>2</td><td>2,7 sn</td><td>2,3 sn</td></tr><tr class="best"><td>4</td><td>2,6 sn</td><td>1,9 sn</td></tr></table></div><div class="backbox"><span class="lab">Kendi sesinle, 0:10</span>Yarın sabah erken kalkıp pazara gideceğim.</div>${btn("primary wide", I.mic(20) + "10 saniye konuş")}${btn("outline wide", I.copy(20) + "Sonuçları kopyala")}</main>`)],
    ["crash", "After a crash, at the next start. There is no cable on this phone, so the reason has to be readable here.", app(`<main class="page"><h1 style="font-size:20px;margin-top:10px">Zweisam geçen sefer kapandı</h1><p class="intro">Ayrıntıları kopyalayıp geliştiren ajana gönderebilirsin. İçinde mesaj yok.</p><div class="trace">Zweisam 0.0-dev-pr3, SM-G935F, Android 8.0.0
java.lang.NoSuchFieldError: No static field EPOCH of type Ljava/time/LocalDate;
  at com.hypergrapher.zweisam.chat.DaysKt.dayLabel(Days.kt:18)
  at com.hypergrapher.zweisam.chat.MessageListKt.MessageList(MessageList.kt:64)</div><div class="row">${btn("outline", "Kapat")}${btn("primary grow", I.copy(20) + "Ayrıntıları kopyala")}</div></main>`)],
  ]],
  ["a1", "A1 Sign-in", [
    ["sign-in", "As in web m1/sign-in, with what the web app got later: the new logo, the soft glow and the eye in the password field. The phone can fill in both fields.", app(`<div class="glowy"></div><main class="sign"><div class="brand">${logo(36)}Zweisam</div><h1>Tekrar hoş geldin</h1><label>E-posta<input class="field" type="email" value="burak@example.com"></label><label>Şifre<span class="eye"><input class="field" type="password" value="sample-only">${btn("icon", eye)}</span></label>${btn("primary wide", "Giriş yap")}</main>`, "plain")],
    ["sign-in-keyboard", "With the keyboard the form scrolls, and the button stays reachable.", app(`<div class="glowy"></div><main class="sign" style="margin:0 auto;padding:6px 22px 12px;gap:12px;flex:1;align-content:center"><h1 style="font-size:24px">Tekrar hoş geldin</h1><label>E-posta<input class="field" type="email" value="burak@example.com"></label><label>Şifre<span class="eye"><input class="field on" type="password" value="sample-only">${btn("icon", eye)}</span></label>${btn("primary wide", "Giriş yap")}</main>${keyboard}`, "plain")],
  ]],
  ["a2", "A2 Conversation", [
    ["chat", "The conversation as the web app shows it today: one picture beside the last message in a row, a letter until there is a photo.", app(head + list(talk) + idle)],
    ["chat-offline", "Opened without a connection. The messages come from the phone, and the notice is the one from the web app.", app(head + `<p class="note warn" style="margin:10px 12px 0">Bağlantı yok. Bağlantı gelince gönderilecek.</p>` + list(talk.slice(2)) + idle)],
  ]],
  ["a3", "A3 Write, translate, send", [
    ["typing-keyboard", "The tightest screen: writing on 360 × 640 with the keyboard open. The dock always wins, the list takes what is left.", app(head + `<main class="list">${bubble(talk[3])}</main><footer class="dock up"><div class="box"><textarea class="field on" rows="2" aria-label="Türkçe yaz">Ararım canım, sekiz gibi. Seni çok özledim.</textarea>${`<button type="button" class="btn icon expand" aria-label="Tam ekran düzenle">${I.grow(20)}</button>`}</div><div class="row">${btn("ghost", "Vazgeç")}<span class="grow"></span>${btn("primary", "Çevir")}</div></footer>${keyboard}`)],
    ["editor-keyboard", "The full-height editor on the same phone. The bar sits on the keyboard.", app(`<header class="top back">${btn("icon", I.shrink())}<h1>Metni düzenle<small>38 kelime</small></h1></header><textarea class="full" aria-label="Metni düzenle">${long}</textarea><footer class="dock"><div class="row">${btn("ghost", I.mic(20) + "Konuşarak ekle")}<span class="grow"></span>${btn("primary", "Çevir")}</div></footer>${keyboard}`)],
  ]],
  ["a4", "A4 Voice", [
    ["mic-ask", "First tap on the microphone: Android's own question. It looks different on newer phones, and the app never draws it.", app(head + list(talk.slice(2)) + idle + dialog(I.mic(26), "<b>Zweisam</b> uygulamasının ses kaydetmesine izin verilsin mi?", "REDDET", "İZİN VER"))],
    ["recording", "As in web m4/recording. The screen stays on. Leaving the app ends the recording and keeps what was said.", app(head + list(talk.slice(2)) + `<footer class="dock up"><p class="center lab">Dinliyorum</p><div class="wave" aria-hidden="true">${wave}</div><p class="time">0:06</p><div class="row">${btn("outline", "Vazgeç")}${btn("primary grow", I.check(20) + "Bitir")}</div></footer>`)],
    ["mic-blocked", "Refused for good. Android doesn't ask a third time, so the button leads to the phone's settings.", app(head + list(talk.slice(2)) + problem("Mikrofona izin yok", "Telefonun ayarlarından mikrofona izin ver ya da yazarak devam et.", btn("outline", "Ayarları aç") + btn("primary grow", "Yazarak devam et")))],
    ["recovered", "If the app was closed or crashed before the text was there. The recording is still on the phone.", app(head + list(talk.slice(2)) + `<footer class="dock up"><b>Son konuşman yarım kaldı</b><p class="intro">2:10 uzunluğundaki kaydın telefonda duruyor.</p><div class="row">${btn("outline", "Sil")}${btn("primary grow", "Yazıya dök")}</div></footer>`)],
  ]],
  ["a5", "A5 Names, settings, photo", [
    ["settings", "The web app's settings, plus the look and the version. Android 8 has no dark setting of its own, so the app needs one. From Android 10 on there is also \"Otomatik\", and it is the default.", app(settings(true))],
    ["photo", "Move and zoom the photo. The web app has this screen, but no mockup shows it.", app(sub("Fotoğrafı ayarla") + `<main class="page"><div class="cropper"></div><div><p class="lab">Yakınlaştır</p><div class="slide"></div></div><div class="row">${btn("outline", "Vazgeç")}${btn("primary grow", "Kaydet")}</div></main>`)],
  ]],
  ["a6", "A6 Notifications", [
    ["lock-screen", "Never who wrote, and never what. Several messages share one notification.", `<div class="app burak" lang="tr"><div class="wall">${status("white")}<p class="clock">08:41</p><p class="date">30 Aralık Çarşamba</p>${push}</div></div>`],
    ["notify-ask", "Only from Android 13 on, where the app has to ask. On the S7 Edge notifications start by themselves after signing in.", app(head + list(talk.slice(2)) + idle + `<div class="veil"><section class="sheet"><h2>Yeni mesaj gelince haber verelim mi?</h2><p>Kilit ekranında mesajın içeriği görünmez.</p>${btn("primary wide", I.bell(20) + "Bildirimleri aç")}${btn("ghost wide", "Şimdi değil")}</section></div>`)],
    ["notify-off", "Switched off in the phone's settings.", app(settings(false, ' data-end'))],
  ]],
  ["a7", "A7 Android extras, optional", [
    ["select", "Marked text in any other app. Android adds the entry to its own menu.", `<div class="app burak" lang="de">${status()}<main class="list" style="background:#e9e4dc"><div class="pick2" style="align-self:center;margin:auto 0 0"><span>Kopyala</span><span>Paylaş</span><span>Zweisam ile çevir</span></div><div style="background:#fff;color:#111;border-radius:10px;padding:10px 12px;margin:4px 40px auto 4px"><mark style="background:#b9dfe3;color:inherit">Kannst du mir sagen, wann der Zug ankommt? Ich hol dich dann ab.</mark></div></main></div>`],
    ["shared", "What comes from another app, in your own language. Nothing is stored or sent. Replying opens the dock.", app(sub("Gelen metin", I.x()) + `<main class="page"><div class="row" style="justify-content:space-between"><span class="lab">Türkçesi şöyle:</span>${seg}</div><p class="trans">Trenin ne zaman geleceğini söyler misin? Seni almaya gelirim.</p><div class="backbox" lang="de">Kannst du mir sagen, wann der Zug ankommt? Ich hol dich dann ab.</div><div class="row">${btn("outline", I.copy(20) + "Kopyala")}${btn("primary grow", "Cevap yaz")}</div></main>`)],
    ["update", "A newer version is on GitHub. Shown at most once a day, and only while nothing is being written.", app(head + `<div class="note" style="margin:10px 12px 0;display:flex;align-items:center;gap:8px"><b class="grow">Yeni sürüm var: 0.1.13</b>${btn("ghost", "İndir")}${btn("icon", I.x(18))}</div>` + list(talk.slice(2)) + idle)],
  ]],
];
