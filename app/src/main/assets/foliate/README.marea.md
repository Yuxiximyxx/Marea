# foliate-js (vendored)

- Upstream: https://github.com/johnfactotum/foliate-js (MIT, see LICENSE)
- Pinned commit: 78914aef4466eb960965702401634c2cb348e9b1
- Vendored subset: view/epub/epubcfi/progress/overlayer/text-walker/comic-book/
  fb2/mobi/fixed-layout/paginator/search/tts + vendor/zip.js + vendor/fflate.js.
  pdf.js/opds/dict/ui not vendored (Marea does not route those formats here).
- Local patch: paginator.js and fixed-layout.js iframe sandbox drops
  `allow-scripts` (book-embedded scripts must never run); shell page CSP
  additionally restricts script-src to 'self' and connect-src to 'self'/blob:.
- reader.html / reader-shell.js are Marea's own shell + minimal JS bridge.
- Local patch (v1.13.3): paginator.js / fixed-layout.js inject blob:
  chapters via iframe srcdoc instead of navigating the iframe to the
  blob: URL (some Android WebViews block that navigation, leaving a
  blank page), with a 15s load timeout.
