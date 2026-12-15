# Copy request analytics

`poem_copy_request` is recorded once when the Copy text menu item invokes the copy action and a poem is available. Each activation is a separate request, including repeated copies of the same poem. Loading, navigation, recomposition, state restoration and observing or consuming feedback do not send events. It reports a request, not successful clipboard delivery.

Parameters are `language`, the selected edition's lowercase two- or three-letter language code (or `unknown` when unavailable or invalid), and `edition_id`, the selected edition's stable integer ID. If no poem is available, no event is sent. No poem or clipboard text, search text, personal identifiers, or arbitrary free text is sent. Analytics exceptions are ignored so that copying and its feedback continue.

## Development-only Firebase DebugView

Live delivery evidence: **PENDING**. On a development device or emulator with a development Firebase project, enable debug mode for the application package (`adb shell setprop debug.firebase.analytics.app com.vuxur.khayyam`). Open Firebase Analytics DebugView for that project and identify the development device in the device selector. Open a poem, select Copy text, and expect `poem_copy_request` with its selected `language` and `edition_id`; repeat Copy and expect another event. Change edition and verify its corresponding parameters. Do not copy sensitive material for this check. Afterwards disable debug mode (`adb shell setprop debug.firebase.analytics.app .none.`) and remove any development-only configuration or test data according to the project's retention policy. DebugView delivery does not establish clipboard delivery.
