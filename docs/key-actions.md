# Send a key from a remote shortcut

Version **0.9** adds **Send key…** to the native shortcut chooser for each of the
six supported buttons. Hold the source button, press Up to reach the added
controls, then move right to Send key. Select a key and confirm Save. Short press
sends the chosen key; long press still opens customization.

Version **0.10** adds **No action** to this list. It consumes short press without
launching an app, sending a key or invoking the button's default handler. Long
press still opens customization, and the chooser displays **No action** as the
current assignment. It needs no root access. Restore default re-enables the
original action; No action is a saved assignment, not an unassigned button.
This applies to the app shortcut handler, not the TV's hardware wake behavior.

Play/Pause is first in the list. Other presets include Play, Pause, Next,
Previous, Stop, Fast forward, Rewind, TV home, Back, Recent apps, volume, mute,
Menu and Search. **Other Android key…** accepts a single letter, a numeric
Android key code or a symbol such as `KEYCODE_F8`. For example, `f`, `F`, `34`
and `KEYCODE_F` all select the F key. Names are case-insensitive and the
`KEYCODE_` prefix is optional. For Space, enter `SPACE` or `62`.
Numbers are interpreted as key codes; use
`KEYCODE_1` to select the digit 1 key. These are Android key codes, not Linux
scan codes. The accepted range follows `KeyEvent.getMaxKeyCode()` on the device.

**TV home** sends the Home key. The native **Google Home** shortcut is a
different action: it opens the smart-home panel or its setup instructions.

The current key appears on the added chooser control. Cancelling a replacement
keeps the saved action. Choosing a favorite app replaces the key action, and
Restore default / Restore all button defaults remove it through the same native
store used for app shortcuts.

Before disabling or uninstalling the module, restore any key or No action
assignments using these controls. Stock Google TV cannot execute the module's
saved key actions; normal favorite-app assignments remain native Google TV data.

## Persistence across updates

Starting with **0.21**, the loaded module checkpoints the native button
configuration in Google TV's private `files/launcherx_shortcut_backup/bindings.pb`.
This directory is separate from Google's `remote_button_configuration` store.
Existing bindings are captured when Home next initializes its shortcut store;
native app assignments, Send key and No action are included. No root grant,
network service or extra LSPosed scope is needed.

An unsupported Home update can temporarily prevent the module from loading.
Stock Home then removes the added Xiaomi button definitions and YouTube's
generic-app mode, discarding their assignments. Once a compatible module loads,
it restores the saved action only when that button or supported mode disappeared.
It keeps the new launcher's button metadata and uses its native store to persist
the recovered assignment. Custom actions remain unavailable during the period
when the hooks cannot load.

Normal edits, **Restore default** and **Restore all button defaults** retain
the extended button definitions, so they update the checkpoint and are not
undone by recovery. A file lock coordinates the launcher processes, atomic
writes protect the checkpoint, and stale native-store callbacks cannot replace
it with an older snapshot. Unchanged configuration does not rewrite the file.

Install this version and restart Google TV before the next update to capture
the existing assignments. The checkpoint survives ordinary APK updates; clearing
Google TV's app data or uninstalling Google TV removes it. It cannot recover
assignments lost before the checkpoint was created. Before intentionally
removing the module, restore custom key actions using the native controls.

`python3 scripts/shortcut_persistence_smoke.py` exercises native chooser saves,
actual stock cleanup with compatibility-refused hooks, recovery, delivered
actions, and individual/all-button resets across another cleanup. It restores
both stores and removes its fixtures. See
[the persistence validation](../validation-shortcut-persistence.json).
The same record includes actual Google-signed APK upgrades from 702401 to
835645 and then 837597, with a forced compatibility refusal during the last
upgrade. The physical TV's 0.20-to-0.21 module update preserved the native store
byte-for-byte and captured its bindings in the checkpoint; see
[TV validation](../validation-tv-shortcut-persistence.json).

## Delivery and access

Starting with **0.14**, all key bindings use Android's input dispatcher, including
Play/Pause and the other media keys. The focused app can handle them as remote
input; unhandled media keys follow Android's media-session fallback. This supports
TV Bro's playback shortcuts even when it has no media session. Earlier versions
sent media keys directly to the media-session system, bypassing the focused app.

Keys run in an explicitly scoped privileged process, introduced in **0.13**.
On the supported Xiaomi TV, select **TvService** (`mitv.service`) in
LSPosed; its existing system UID already has `INJECT_EVENTS`. Without that service,
select **System Framework**. Reboot after adding either scope or updating its code.
The companion app and Google TV need no Magisk superuser grant.

The companion's provider accepts only the verified owner-user Google TV UID. It
checks the installed APK identity on every call. Starting with **0.25**, a
successful full compatibility verification is also recorded in the companion's
private preferences, so Android reclaiming that process does not force the next
press to scan the launcher again. The receipt covers the launcher and module
versions, update times, base APKs and every split APK, including paths, filesystem
identities, sizes and modification/change times. Replacing either package or
changing an APK invalidates it. Missing or stale receipts require the same full
verification as before; they never enable an unsupported launcher. The first
request after an update can still pay that verification cost. The compatibility
resolver's in-memory cache uses the same complete APK identity.

Requests to the input host require the module-defined signature permission; an unrelated app
cannot obtain it just by requesting it. Persistent hooks also verify that the
installed module signer and permission owner have not changed. Only validated integer key codes and
`prepare`/`send` operations are accepted. Expired requests are rejected.

Saving any key binding probes TV service first, then System Framework. It
refuses to change the binding if neither hook is available. Delivery uses only
the selected host and is never retried after an uncertain result. The input host
uses a separate handler thread, so delivery does not block the system main thread.
There are no `su` commands, subprocesses, listening sockets or root-worker relays.
Stopping the companion app discards its in-memory host and launcher verification;
the next press reconnects through the same authenticated path, reusing the
private receipt when both installations are unchanged.

`LauncherXLocal` logs whether caller verification was `Verified` or `Reused`,
with its elapsed time. Each `Key request` reports `authorization_ms`,
`delivery_ms`, `total_ms` and success. `Sent shortcut key` also reports `send_ms`
and `source_age_ms`, measured on Android uptime from the original key event to
completed dispatch (`-1` means no source event was available). These timings
include input delivery acknowledgement, not the app's next rendered frame.

The historical 0.11 emulator measurements (5 ms median F8 delivery) described the
previous root worker. Current restart and delivery checks are recorded in
[idle key latency validation](../validation-key-idle-latency.json).
Short actions still execute on release so holding the source button can customize it.

Each action sends a down/up pair. Application handling and Android policy
determine its effect; this is not a chord or held-key action. Generated keys are
marked so that another Send key binding cannot recursively send more keys.
Managed profiles cannot execute the added key actions.

## Validation

`python3 scripts/key_latency_smoke.py --lifecycle` measures Android uptime from
source-key release to the fixture's actual delivered event. It excludes host
ADB and sender startup time. It checks caller rejection after caching, companion
restart, receipt reuse, same-version module reinstallation, a missing receipt,
APK metadata changes, invalid keys, unknown operations and expired requests.
The [0.14 latency report](../validation-key-latency.json) records historical
emulator delivery timings. That deployment did not measure physical remote or
screen-rendering latency.

Version **0.25** restart/cache checks on reviewed **702401** and contract-matched
**844981**, plus the **844979** TV diagnosis and post-update measurements, are in
[idle key latency validation](../validation-key-idle-latency.json). On the TV,
the observed cold physical Star press took 6.739 seconds to reach SmartTube.
Android's exit history identified repeated low-memory kills of the companion;
its next request rescanned the launcher's code. The updated companion reuses
verification after a restart. First use after an installation change still
performs the full check. Each validation record distinguishes physical presses,
ADB input and emulator fixtures.

`python3 scripts/no_action_smoke.py` covers No action on all six Google receiver
paths, process-restart persistence, long-press editing, cancellation, restoration
and replacing it with Play/Pause or a custom key. See
[validation-no-action.json](../validation-no-action.json).

`python3 scripts/key_actions_smoke.py` uses the real native chooser and store,
an Android MediaSession with a silent AudioTrack, and a focused activity that
records delivered keys. It also exercises the module's authenticated broker and
scoped input hook, including saving and delivering `f`, `F`, `34` and `KEYCODE_F`
through the custom-key dialog. This fixture is not a third-party media player.

`python3 scripts/media_routing_smoke.py` opens a generated local HTML5 video in
the real TV Bro 2.1.6, verifies it has no media-button session, and checks that a
saved Play/Pause binding pauses and resumes playback exactly once per press.
It repeats the check after stopping the companion, with its superuser policy
denied throughout. The script restores TV Bro's private data, shortcut assignments
and the original policy. See [validation-media-routing.json](../validation-media-routing.json).

The script backs up and restores the native shortcut store and removes its
fixture APK and receiver helper. See
[validation-key-actions.json](../validation-key-actions.json) for the tested
build and checks. Version 0.14 was installed on the physical TV with assignments
preserved and receiver/input hooks reloaded; deployment did not exercise key
actions or No action. See [0.14 TV update](../validation-tv-media-routing.json)
and the [prior user-assisted remote checks](../validation-tv-remote.json).
