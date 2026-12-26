# Validation and profiling

Run the [offline build and checks](../../README.md) with the shared lock. Compare the exact input filenames and hashes to the approved fixture. Inspect the built JAR for dependency metadata, duplicate classes, unexpected nested JARs, runtime test hooks and distribution-specific references. Run tools/client_ref_scan.py and review every hit for correct side isolation. Test the actual artifact with a dedicated server and client.

The Gradle test task runs the functional suite. perfCheck and fieldPreview are separate verification tasks. For render benchmarks set BULWARK_BENCH, BULWARK_LARGE_BENCH and BULWARK_GOLDEN to writable evidence locations. Use matching local LWJGL natives, set BULWARK_BENCH_CULL=true and check the XML for skips. Always force a fresh test task after changing benchmark settings. Keep the same scene list, JVM, hardware and camera for comparisons. Record frame percentiles separately from CPU submission cost.

The offline preview uses the same fixed reaction seed as the render comparisons. Run fieldPreview twice with the same scenes, fonts and JVM when checking repeatability. Older impact sheets used a fresh random seed on each run. Compare the geometry with the render harness and keep the original reference files.

Test fresh worlds and a restored matching world plus binaries on isolated copies. Include reload, consecutive boots, dismantling, late join, loss of energy, permissions, dimension change and a second observer. Never apply a fixture script to a real world or player profile. Preserve reports outside the source tree.

## GameTests on a disposable server

The classes in [bwprobe](../../src/test/java/com/en001/bwprobe) need a running NeoForge server, so Gradle's `test` task compiles them but does not count them. The [server lab](../../tools/server_lab/README.md) loads them as a small test mod next to the packaged Bulwark JAR, creates the empty rooms and runs all of them. Run them before a release and after changes to energy, perks, passage, packets, ships or saves. The same tool plays the console scripts for stop, kill, unloaded chunks, broken saves and worlds of an older version.

The interaction probe `StandaloneInteractions` holds two older cases:

- `cachedInputs` holds on to outer item and energy capabilities while replacing a Big with a Large. The previous controller must reject fuel. The shared part must route simulations and transfers to the replacement, return a spent bucket once and stop accepting input on teardown.
- `moduleEdits` gives a generator an owner and binds each module explicitly to isolate edit decisions from scan timing. Two NeoForge fake players exercise the wrench, sensor mode, frequency dials, trust revocation and projector card insertion and removal.

Require every test to run and pass, then check server exit and the JAR hash. Fake players do not exercise authentication, Table network delivery, client rendering or another mod's claims. Follow the [client and two-player checks](manual-tests-0.12.md) separately.
