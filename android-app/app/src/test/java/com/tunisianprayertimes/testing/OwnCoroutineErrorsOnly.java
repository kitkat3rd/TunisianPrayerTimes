package com.tunisianprayertimes.testing;

import kotlinx.coroutines.test.TestScopeKt;
import org.robolectric.pluginapi.TestEnvironmentLifecyclePlugin;

/**
 * Robolectric calls this before every test, in the test's own sandbox. The app keeps process-wide work that outlives a
 * screen on purpose (a re-plan after a place change, the Quran packs' states); a piece of it left from an earlier test
 * can fail once Robolectric has closed that test's application. runTest would report such a failure in whichever test
 * comes next, so a test reports only its own coroutines' failures.
 *
 * <p>kotlinx-coroutines-test's switch for this is internal in Kotlin and a public static on the JVM, hence Java. Listed
 * in META-INF/services, as Robolectric finds its plugins.
 */
public final class OwnCoroutineErrorsOnly implements TestEnvironmentLifecyclePlugin {
    @Override
    public void onSetupApplicationState() {
        TestScopeKt.setCatchNonTestRelatedExceptions(false);
    }
}
