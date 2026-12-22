# SEA Editor extensions · API 1

[Import Lua macros and build Studio extensions · API 2](STUDIO.md)

[العربية](README.ar.md) · [Compatibility policy](COMPATIBILITY.md)

## Install and try a package

1. Open a project copy. Choose Tools → Extensions → Import extension and select a .sea.json file. Check the ID, version and permissions. Author names are self-declared. Verify the source before installing.
<p><img width="30%" src="images/menu.png" alt="menu"> <img width="30%" src="images/library.png" alt="library"> <img width="30%" src="images/install.png" alt="install"></p>
2. Choose Run, start with one selected line, adjust the sliders and preview. For generated ASS layers, libass renders only the additions. Scrub to check movement.
<p><img width="30%" src="images/installed.png" alt="installed"> <img width="30%" src="images/controls.png" alt="controls"> <img width="30%" src="images/preview.png" alt="preview"></p>
3. In this local emulator test the sign moves right. Applying adds two lines spanning 1000–5000 ms. Undo restores the single Arabic cue. Disable or remove packages in the library. The pictured test package stays local.
<p><img width="30%" src="images/motion.png" alt="motion"> <img width="30%" src="images/applied.png" alt="applied"> <img width="30%" src="images/undo.png" alt="undo"></p>

## Design for one reviewable change

Choose the smallest permission set. SEA runs synchronous JavaScript in an [Android sandbox](https://developer.android.com/reference/androidx/javascriptengine/JavaScriptSandbox). There is no DOM, filesystem access or Lua loader. Execution stops if WebView lacks the required isolation features.

Create manifest.json using the layout below. Write a strict function body in main.js. Return plain data directly. For a timing identity check use `return cues.map(({startMs,endMs}) => ({startMs,endMs}))`. Expect no edits. Run the commands from the repository root with Node.js 18+. Packaging checks syntax and metadata and writes a new file. The second command checks the platform contract. Test your logic separately in SEA.

~~~json
{
  "api": 1, "id": "org.example.tool", "version": 1,
  "name": "Tool", "nameAr": "أداة", "author": "Your name",
  "description": "Describe the effect and scope",
  "descriptionAr": "حدّد الأثر والنطاق",
  "engine": "timing", "permissions": ["timing.write"],
  "controls": [{"key":"offset","label":"Offset (ms)","labelAr":"الإزاحة (مللي ثانية)","min":-500,"max":500,"initial":0}]
}
~~~

~~~sh
node tools/sea-pack.mjs manifest.json main.js tool-v1.sea.json
node tools/check-api-1.mjs
~~~

[JSON Schema](api-1.schema.json) · [Packager](../../tools/sea-pack.mjs) · [Helpers](../../app/src/main/assets/sea-api-1.js)

~~~js
// API 1 · input shape
project = {api:1, format:"ASS", width:1920, height:1080, styles:["Default"], positionMs:1500}
cues = [{index:7, startMs:1000, endMs:2000, parts:["SEA"], style:"Default", layer:0,
         syllables:[{text:"SEA", startMs:1000, endMs:1200, tag:"k"}]}]
options = {offset:0}
response = null
~~~

| engine | permissions | Output / ناتج توضيحي |
|---|---|---|
| javascript | ["text.write"] | `[["SEA"]]` |
| timing | ["timing.write"] | `[{"startMs":1010,"endMs":2010}]` |
| ass-layers | ["ass.generate"] | `[{"source":7,"layer":1,"x":960,"y":540,"text":"SEA"}]` |

### ASS · [LayerApi.kt](../../app/src/main/kotlin/com/subtitleedit/android/extensions/LayerApi.kt)

| Field / الحقل | Range / المجال |
|---|---|
| x, y, to [x,y], clip [left,top,right,bottom] | −16384…16384 |
| anchor, layer | 1…9 (default 5), 0…999 |
| text / polygon | 1…512 chars / 3…64 × [x,y] (−4096…4096) |
| fade [inMs,outMs] | 0…60000 each, sum ≤ duration |
| color, outlineColor, alpha | #RRGGBB, #RRGGBB, 0…255 |
| size, border, shadow, blur | 1…320, 0…30, 0…30, 0…12 |
| scaleX, scaleY | 1…400 % |
| rotation, endRotation, rotateX, rotateY | ±3600°, ±3600°, ±360°, ±360° |

~~~js
sea.clamp(n, low, high)
sea.lerp(a, b, t)
sea.smooth(t)
sea.bezier(a, b, c, d, t)
sea.rgb(r, g, b)
sea.rotate(x, y, degrees)
sea.slices(cue, count) // [{source, startMs, endMs, t, next}, ...]
~~~

## Input and output rules

- Keep a stable lowercase ID like org.example.tool and increase version on updates. Define up to eight sliders with unique keys and integer bounds within ±16384. Set initial inside the range and read options.offset.
- index is the original one-based cue number. Selection and skipped empty or drawing cues can leave gaps. Use PlayRes coordinates, millisecond times and an optional empty syllables array for lines without karaoke.
- Text results must preserve the order and count of cues and parts. Keep nonblank parts populated. Leave markup and line breaks to SEA. Timing requires one result per cue in order, integer times within 0…359999990 ms and a minimum duration of 10 ms for ASS or 1 ms for SRT/VTT. ASS also accepts an existing style and a layer.
- For signs, scale coordinates to project dimensions. Supply source from cue.index, layer, x, y and exactly one of text or polygon. Avoid braces, control characters and backslashes in text. Inherit the source interval or keep startMs and endMs inside it. Use to for movement and clip for a positive rectangle. Split motion with slices into 1–300 intervals of at least 10 ms. Use t and next for calculations only. Return only supported keys. Limit output to 300 additions overall. Running twice can append duplicates.
- Package and result each fit in 128 KiB. Batch within 500 cues, 64k characters and 8192 characters per line. Each evaluation has a five-second timeout.

## Connect an external API

Append network.post to permissions. Specify a fixed HTTPS endpoint such as https://example.org/translate without port, credentials, query or fragment. Pass request.js after the output filename. This function body returns a JSON object containing the minimum necessary data. On consent SEA makes one POST and evaluates main.js in a fresh isolate with the JSON response available as response. Validate ordering and reject incomplete replies. Keep secrets out of packages. SEA sends the optional Bearer token to the chosen service. Trust that service before sending. Undo cannot recall transmitted data.

## Distribution checklist

Test mixed Arabic and English, markup, karaoke, slider extremes, noncontiguous selections, cancellation, offline operation and incomplete replies. Preview, apply, undo and reopen an exported copy. Document version, permissions, data handling and limits. If installation fails, check the schema, permission order and version. Recompute stale previews.
