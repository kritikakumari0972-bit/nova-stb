package com.nova.stb.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemPackagePolicyTest {
    @Test
    fun recognizesObviousPromoPackageSegments() {
        assertTrue(SystemPackagePolicy.isSafeCandidate("com.jio.bootads"))
        assertTrue(SystemPackagePolicy.isSafeCandidate("com.vendor.promo.service"))
        assertTrue(SystemPackagePolicy.isSafeCandidate("com.example.adservice.client"))
        assertTrue(SystemPackagePolicy.isSafeCandidate("com.jio.stbadservice"))
    }

    @Test
    fun refusesCoreSystemAndLauncherPackages() {
        assertFalse(SystemPackagePolicy.isSafeCandidate("com.google.android.tvlauncher"))
        assertFalse(SystemPackagePolicy.isSafeCandidate("com.android.systemui"))
        assertFalse(SystemPackagePolicy.isSafeCandidate("com.android.settings"))
        assertFalse(SystemPackagePolicy.isSafeCandidate("com.jio.packageinstaller"))
    }

    @Test
    fun refusesUnrelatedOrMalformedPackageNames() {
        assertFalse(SystemPackagePolicy.isSafeCandidate("com.example.player"))
        assertFalse(SystemPackagePolicy.isSafeCandidate("not-a-package"))
        assertFalse(SystemPackagePolicy.isSafeCandidate("/system/app/ads.apk"))
    }
}
