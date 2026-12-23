# Forge 1.20.1: world-anchored fields (1.0.0, private candidate 2)

The previously frozen artifact and its manifest remain historical. Use the SHA in render-rc2.json for the replacement **only for Forge 1.20.1**. The five other artifacts retain their old pins. Mod version, saves, networking and all server-side mechanics are unchanged.

Forge 47.4.32's AFTER_LEVEL event supplies a projection pose stack, not the camera-rotated view passed into LevelRenderer. Submitting camera-relative positions through it left the ward attached to the screen, even for an active placed lantern. Submit the same geometry after particles, while the actual level view is available. The outer renderer and its compiled Wire inner class were the only changed archive entries.

In matching 1280×720 local gameplay captures, a held Cube matched a world-space painted perimeter when turning through 0, 30, 45 and 90 degrees. With the old JAR the cyan line was inside the middle half of the reference band in 0 of 950 sampled columns across each angle; with the candidate it was in 948–950 of 950. With the placed ward, turning left or right moved both field and lantern through the frame together. These controls included real local client and dedicated server with the identical candidate, plus a zombie repelled from the placed field (2 wear). Adaptive and ground-outline smoke-tested in a separate disposable client. The lamp block itself was visible in 20 views of the original build covering lit/dim, floor/chain, angles and distance, so no model or texture was altered.

All visuals were tested with software rendering, not every shader pack, graphics mode, driver or hardware configuration. Mods and saves in other personal profiles were not modified. The candidate is private.
