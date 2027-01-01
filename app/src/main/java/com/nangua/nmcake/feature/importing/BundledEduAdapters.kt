package com.nangua.nmcake.feature.importing

import android.content.Context

/**
 * Adapters shipped inside the APK. They are always listed and resolve their scripts from
 * `assets/edu_bundled/`, so importing works without fetching any upstream warehouse index.
 */
internal object BundledEduAdapters {
    private const val AssetRoot = "edu_bundled"
    private const val BundledGeneration = "bundled-v1"

    val all: List<EduAdapter> = listOf(
        EduAdapter(
            school = EduSchool(
                id = "GDPI",
                name = "广东理工职业学院",
                folder = "GDPI",
                initial = "G"
            ),
            adapterId = "GDPI_01",
            adapterName = "广东理工职业学院教务",
            category = "BACHELOR_AND_ASSOCIATE",
            assetJsPath = "gdpi.js",
            importUrl = "https://ehall.ougd.cn/",
            maintainer = "南瓜馅月饼",
            description = "广东理工职业学院正方新版教务（jwgl.gdpi.edu.cn）。请先通过学校服务大厅用学号密码登录，进入「理工教务管理系统 → 进入服务」后打开本适配导入；脚本会自动读取学年学期、校历与课表，上课时间按学校作息自动设置。",
            warehouseGeneration = BundledGeneration,
            source = EduAdapterSource.BUNDLED
        ),
        EduAdapter(
            school = EduSchool(
                id = "GZIEC",
                name = "广州涉外经济职业技术学院",
                folder = "GZIEC",
                initial = "G"
            ),
            adapterId = "GZIEC_01",
            adapterName = "广州涉外经济职业技术学院教务",
            category = "BACHELOR_AND_ASSOCIATE",
            assetJsPath = "gziec.js",
            importUrl = "https://jwsoft.gziec.edu.cn/xtgl/login_slogin.html",
            maintainer = "南瓜馅月饼",
            description = "广州涉外经济职业技术学院正方新版教务（jwsoft.gziec.edu.cn）。在应用内用学号密码登录教务系统后直接导入；脚本会自动读取学年学期、校历与课表，上课时间按学校作息自动设置（教务未配置作息时使用内置作息，可在应用内调整）。",
            warehouseGeneration = BundledGeneration,
            source = EduAdapterSource.BUNDLED
        )
    )

    fun script(context: Context, adapter: EduAdapter): String =
        context.assets.open("$AssetRoot/${adapter.assetJsPath}").bufferedReader().use { it.readText() }
}
