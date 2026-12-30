package com.nangua.nmcake.core.identity

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIdentityTest {
    private val production = AppIdentity.PRODUCTION_PACKAGE_NAME

    @Test
    fun legacyV115BackupIsTrustedByProduction() {
        assertTrue(
            AppIdentity.isTrustedBackupSource(
                AppIdentity.LEGACY_PACKAGE_NAME,
                production
            )
        )
    }

    @Test
    fun productionBackupIsTrustedByProduction() {
        assertTrue(AppIdentity.isTrustedBackupSource(production, production))
    }

    @Test
    fun releaseEditionsCanRestoreEachOthersBackups() {
        val publishedColorOsPackage = AppIdentity.COLOROS_PACKAGE_NAME
        AppIdentity.requireTrustedBackupSource(production, publishedColorOsPackage)
        AppIdentity.requireTrustedBackupSource(publishedColorOsPackage, production)
    }

    @Test
    fun sleepDownBackupsAreCompatibleWithNMcake() {
        for (source in listOf(
            AppIdentity.SLEEPDOWN_PACKAGE_NAME,
            AppIdentity.SLEEPDOWN_COLOROS_PACKAGE_NAME,
            "${AppIdentity.SLEEPDOWN_PACKAGE_NAME}.debug",
            "${AppIdentity.SLEEPDOWN_PACKAGE_NAME}.benchmark",
        )) {
            assertTrue("$source should be restorable", AppIdentity.isTrustedBackupSource(source, production))
            assertTrue("$source should be restorable by debug", AppIdentity.isTrustedBackupSource(source, "$production.debug"))
        }
        assertTrue(
            AppIdentity.isTrustedBackupSource(
                "$production.debug",
                AppIdentity.SLEEPDOWN_PACKAGE_NAME
            )
        )
    }

    @Test
    fun colorosEditionKeepsItsOwnAndLegacyMigrationPaths() {
        val coloros = AppIdentity.COLOROS_PACKAGE_NAME
        AppIdentity.requireTrustedBackupSource(coloros, coloros)
        AppIdentity.requireTrustedBackupSource(AppIdentity.LEGACY_PACKAGE_NAME, coloros)
    }

    @Test
    fun editionSupportDoesNotTrustLookalikesOrUnrelatedPackages() {
        for (target in listOf(production, AppIdentity.COLOROS_PACKAGE_NAME)) {
            for (source in listOf("$production.fake", "$production.release",
                "${AppIdentity.COLOROS_PACKAGE_NAME}.fake", "com.xiaomanjun.sleepdownschedule.fake",
                "com.fake.sleepdown")) {
                assertFalse("$source must not be accepted by $target",
                    AppIdentity.isTrustedBackupSource(source, target))
            }
        }
    }

    @Test
    fun unknownPackageIsRejected() {
        assertFalse(AppIdentity.isTrustedBackupSource("com.fake.sleepdown", production))
    }

    @Test
    fun debugPackageTrustsCompatibleBackupsAndLegacy() {
        val debug = "$production.debug"
        assertTrue(AppIdentity.isTrustedBackupSource(debug, debug))
        assertTrue(AppIdentity.isTrustedBackupSource(AppIdentity.LEGACY_PACKAGE_NAME, debug))
        assertTrue(AppIdentity.isTrustedBackupSource(production, debug))
        assertTrue(AppIdentity.isTrustedBackupSource(AppIdentity.COLOROS_PACKAGE_NAME, debug))
    }
}
