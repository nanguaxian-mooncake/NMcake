package com.nangua.nmcake.core.identity

object AppIdentity {
    const val PRODUCTION_PACKAGE_NAME = "com.nangua.nmcake"
    const val COLOROS_PACKAGE_NAME = "com.nangua.nmcake.coloros"
    const val LEGACY_PACKAGE_NAME = "com.example.courseschedule"
    const val SLEEPDOWN_PACKAGE_NAME = "com.xiaomanjun.sleepdownschedule"
    const val SLEEPDOWN_COLOROS_PACKAGE_NAME = "com.xiaomanjun.sleepdownschedule.coloros"

    // Both release editions and the compatible SleepDown / debug builds share the same backup
    // protocol. Keep this an exact allowlist so unrelated packages retain their isolation.
    private val compatibleBackupPackages = setOf(
        PRODUCTION_PACKAGE_NAME,
        COLOROS_PACKAGE_NAME,
        "$PRODUCTION_PACKAGE_NAME.debug",
        "$PRODUCTION_PACKAGE_NAME.benchmark",
        SLEEPDOWN_PACKAGE_NAME,
        SLEEPDOWN_COLOROS_PACKAGE_NAME,
        "$SLEEPDOWN_PACKAGE_NAME.debug",
        "$SLEEPDOWN_PACKAGE_NAME.benchmark",
    )

    fun isTrustedBackupSource(sourcePackageName: String, currentPackageName: String): Boolean =
        sourcePackageName == currentPackageName ||
            sourcePackageName == LEGACY_PACKAGE_NAME ||
            (sourcePackageName in compatibleBackupPackages && currentPackageName in compatibleBackupPackages)

    fun requireTrustedBackupSource(sourcePackageName: String, currentPackageName: String) {
        require(isTrustedBackupSource(sourcePackageName, currentPackageName)) {
            "备份来源 package 不受信任"
        }
    }
}
