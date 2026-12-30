// Writes docs/mockups/android.html. Needs only Node: node docs/mockups/src/build.mjs
import { readFileSync, writeFileSync } from "node:fs";
import { groups } from "./android.mjs";
const read = f => readFileSync(new URL(f, import.meta.url), "utf8");
const css = read("../web/src/page.css") + read("../web/src/app.css") + read("android.css");
const shot = (g, [id, text, html]) => `<figure class="shot"><figcaption><code>${g}/${id}</code> ${text}</figcaption><div class="phone s7" inert>${html}</div></figure>`;
const total = groups.reduce((n, g) => n + g[2].length, 0);
writeFileSync(new URL("../android.html", import.meta.url), `<!DOCTYPE html>
<html lang="en">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Zweisam for Android</title>
<meta name="claude:search" content="Mockups of an Android chat app called Zweisam, for two people who write in Turkish and German. Phone screens side by side: speed test, sign-in, conversation, writing, voice recording, settings, notifications. A button switches between light and dark.">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Figtree:wght@400;500;600;700&display=swap">
<style>
${css}.shot figcaption{min-height:6.4em}.shot figcaption code{display:block;font-weight:700;color:var(--pink)}</style></head>
<body>
<section class="pband live"><div class="pin" style="display:block"><h1>Zweisam for Android</h1><p class="lead">The ${total} screens that differ from the web app, at the size of the Galaxy S7 Edge (360 × 640). Every other screen looks like the web mockups. Messages, names and times are samples.</p><button type="button" class="pbtn" data-theme>Light or dark</button></div></section>
${groups.map(([g, name, list]) => `<section class="pband" id="${g}"><div class="pin"><h2>${name}</h2><div class="grid">
${list.map(s => shot(g, s)).join("\n")}
</div></div></section>`).join("\n")}
<script>
const root = document.documentElement;
if (root.dataset.theme === "dark" || (!root.dataset.theme && matchMedia("(prefers-color-scheme:dark)").matches)) root.classList.add("dark");
document.querySelector("[data-theme]").addEventListener("click", () => root.classList.toggle("dark"));
for (const el of document.querySelectorAll(".list,[data-end]")) el.scrollTop = el.scrollHeight;
</script>
</body></html>
`);
console.log("written", total, "screens");
