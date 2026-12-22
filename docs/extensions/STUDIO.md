# Aegisub macros and Studio API 2

[العربية](STUDIO.ar.md) · [API 1](README.md)

## Import without writing code

1. Open a copy of a standard ASS project and select a cue. Choose Tools → Extensions → Import extension. Select the original UTF-8 .lua file. See ZIP instructions below. Keep the original extension.
2. SEA checks command registration in isolation and prepares a private local package. Review the command name and permissions. Shared style edits can affect unselected lines. Your Lua source remains unchanged.

<p><img width="30%" src="images/lua-home.png" alt="lua-home"> <img width="30%" src="images/lua-install.png" alt="lua-install"> <img width="30%" src="images/lua-installed.png" alt="lua-installed"></p>

3. Install, run, choose one command and preview the selection. If a form opens, fill it out, select a button and preview again.

<p><img width="30%" src="images/lua-command.png" alt="lua-command"> <img width="30%" src="images/lua-form.png" alt="lua-form"></p>

4. Review the before/after text and any global style edits. Apply once, check undo, then save a separate copy. Screenshots show a local test macro, which is not distributed.

<p><img width="30%" src="images/lua-diff.png" alt="lua-diff"> <img width="30%" src="images/lua-applied.png" alt="lua-applied"> <img width="30%" src="images/lua-undo.png" alt="lua-undo"></p>


## Existing SEA packages

Keep API 1 packages as they are. In this emulator test the legacy layer package was installed alongside the Lua macro. Its libass preview ran without repackaging.

<p><img width="30%" src="images/lua-both.png" alt="lua-both"> <img width="30%" src="images/lua-legacy.png" alt="lua-legacy"></p>

## Troubleshooting

| Symptom | Next step |
|---|---|
| Missing module at import | Choose Add Lua libraries and select all trusted dependencies together, excluding the main file. Supply foo.lua for require("foo") or a.b.lua for require("a.b"). |
| Registers but fails at runtime | Some macros load dependencies only when run or call desktop-only functions. Share the function name and error with the author, keeping your project private. |
| No commands | Use a macro calling aegisub.register_macro. Libraries alone cannot run. |
| Higher version required | Identical imports keep the installed package. Changing source creates a separate ID. |
| Invalid result | Try a smaller selection, standard V4+ style fields, UTF-8 and valid timings. |
| Sandbox unavailable | Check Android System WebView updates and isolation support. |

### Automation 4 compatibility on main

**Published 0.23 requires manual extraction.** On main choose Lua or ZIP directly. Supply one file registering commands or a main.lua entry plus up to 12 modules. For require("tools.qa"), place tools/qa.lua next to main.lua or under include/. Import independent commands separately. ZIP is read in memory with a 1 MiB compressed and expanded limit. The resulting package must fit in 128 KiB.

**For karaoke** work on a copy of a standard ASS project. Select cues, then enable “Include all ASS comments and templates” only for trusted files. Templates can execute code and modify comments outside the selection. Review style, comment and fx changes together before applying. For sequential dialogs preview again after each response. Up to eight Lua forms are replayed from the start.

The adapter includes karaskel, utils, cleantags and selected Unicode, color and karaoke functions. Android text_extents metrics can differ from desktop font selection and layout. Limit 512 measurements and 300 comments. Only selected header fields are exposed read-only. Some filter-only scripts without configuration can run as commands. The isolated Fengari Lua 5.3 runtime does not provide LuaJIT, FFI, MoonScript, binary libraries, arbitrary system access or the entire Aegisub API.

[Testing and source notes](AUTOMATION.md)

## Developer workflow

Keep existing API 1 packages unchanged. For Studio, put the manifest in manifest.json and the synchronous body in main.js. Run the commands from the repository root. Request only required inputs after ass.write. Studio is offline. Keep user data out of logs.

### Studio · API 2

[JSON schema](api-2.schema.json) · [Host](../../app/src/main/kotlin/com/subtitleedit/android/extensions/Studio.kt) · [JavaScript SDK](../../app/src/main/assets/sea-api-2.js)

~~~json
{
  "api": 2, "engine": "studio",
  "id": "org.example.studio", "version": 1,
  "name": "Title", "author": "Publisher",
  "description": "Describe the edits and required inputs",
  "permissions": ["ass.write"]
}
~~~

~~~sh
node tools/sea-pack.mjs manifest.json main.js tool.sea.json
node tools/check-api-1.mjs
node tools/check-api-2.mjs
~~~

~~~js
// Input reference · مرجع المدخلات
input.project     // api, width, height, positionMs, styles, format
input.selection   // [2,3,...]  one-based row indices
input.options     // {key: integer}
input.rows        // style[], dialogue[] in one array
input.media       // approved snapshots only
input.answer      // {button,values} after one form
// Return the complete rows array · أعد جميع الصفوف
return {rows: input.rows}
~~~

| Permission | Input | Shape |
|---|---|---|
| ass.write | input.rows | style + dialogue |
| frames.read | input.media.frames | [frame(t), frame(t+100ms)] |
| ocr.read | input.media.ocr | [Japanese, Latin] |
| audio.read | input.media.peaks | 480 peaks / 2000 ms |
| file.read | input.media.file | UTF-8 |
| model.read | input.media.model | JSON |

~~~js
studio.pixel(frame, x, y)            // [r,g,b]
studio.track(a,b,x,y,8)              // {x,y,error} or null
studio.infer(model, features)        // number[]
// Model layout · بنية النموذج
({layers:[{weights:[[1,2]],bias:[0],activation:"relu"}]})
// Optional first response · نموذج اختياري
({prompt:{fields:[{class:"edit",name:"label",label:"Text",text:""}],buttons:["OK","Cancel"]}})
~~~

| class | Fields |
|---|---|
| dialogue | text, start_time, end_time, style, layer, actor, effect, margin_l, margin_r, margin_t, comment=false |
| style | name, fontname, fontsize, color1…color4, bold, italic, underline, strikeout, scale_x, scale_y, spacing, angle, borderstyle, outline, shadow, align, margin_l, margin_r, margin_t, encoding |

[Automation 4 interface](https://aegisub.org/docs/latest/automation/lua/subtitle_file_interface/) · [SEA adapter](../../app/src/main/assets/automation.lua) · [Fengari 0.1.5](https://github.com/fengari-lua/fengari) · [ML Kit](https://developers.google.com/ml-kit/vision/text-recognition/v2/android)

### Rules and limits

- Copy complete rows. Index input.rows[i-1] for each one-based selection value. Preserve raw ASS tags. Use literal ASS line breaks instead of physical newlines. Keep durations ≥10 ms and styles valid. margin_t maps to MarginV. Standard V4+ fields only. Returned dialogue replaces selection slots in order. Extra rows follow the last selected slot. Leave at least one project cue.
- Up to 500 source cues, 300 additions, 256 styles and 8192 characters per line. Package including up to 12 libraries and result each fit in 128 KiB. Five seconds per evaluation. Test small batches and reopen exported files in a libass player.
- Frames are sampled near the playhead at width 160. Multiply zero-based pixel coordinates by the project-to-frame scale. Tracking uses a 5×5 patch and a search radius up to 32. Stay two pixels from edges and inspect the error. Actual frames depend on the decoder. Japanese and Latin OCR use the larger current frame. Audio covers the next two seconds.
- User-selected UTF-8 text and JSON models each fit in 128 KiB. No unrestricted storage access. Local inference supports dense layers with one weight row per output, biases and linear, relu, sigmoid or tanh activations. Native model binaries and large language models are unsupported.
- Return prompt on the first pass and read input.answer.values as strings on replay. Check for cancellation. Use up to 24 fields and six buttons. Supported classes are label, edit, textbox, intedit, floatedit, dropdown, checkbox, color and alpha. Colors use text inputs. The host controls layout. Never request secrets. Test denied consent, dismissals, undo and upgrades.
