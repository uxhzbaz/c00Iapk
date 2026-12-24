package com.example.c001apk.ui.others

import android.annotation.SuppressLint
import android.widget.ImageView
import android.widget.TextView
import com.drakeet.about.AbsAboutActivity
import com.drakeet.about.Card
import com.drakeet.about.Category
import com.drakeet.about.Contributor
import com.drakeet.about.License
import com.drakeet.about.Line
import com.example.c001apk.BuildConfig
import com.example.c001apk.R

class AboutActivity : AbsAboutActivity() {

    @SuppressLint("SetTextI18n")
    override fun onCreateHeader(icon: ImageView, slogan: TextView, version: TextView) {
        icon.setImageResource(R.drawable.ic_launcher_foreground)
        slogan.text = applicationInfo.loadLabel(packageManager)
        version.text = "${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})"
    }

    override fun onItemsCreated(items: MutableList<Any>) {
        items.add(Category(getString(R.string.about)))
        items.add(
            Card(
                "fake coolapk\n\n这软件能用，全靠借鉴 coolapk-desktop 和 c001apk_next。" +
                    "\n感谢两个项目在接口、功能与交互上的探索。"
            )
        )

        items.add(Category(getString(R.string.about_developer)))
        items.add(
            Contributor(
                R.drawable.cont_author,
                "bggRGjQaUbCoE",
                "Developer & Designer",
                "https://github.com/bggRGjQaUbCoE"
            )
        )
        items.add(Line())
        items.add(
            Contributor(
                R.drawable.cont_klxiaoniu,
                "klxiaoniu",
                "Developer & Collaborator",
                "https://github.com/klxiaoniu"
            )
        )

        items.add(Category(getString(R.string.about_maintainer)))
        items.add(
            Contributor(
                R.drawable.tongzhen,
                "同真",
                "Maintainer",
                "https://github.com/uxhzbaz"
            )
        )
        items.add(Line())
        items.add(
            Contributor(
                R.drawable.claude,
                "Claude",
                "Maintainer",
                "https://claude.ai"
            )
        )

        items.add(Category(getString(R.string.feedback)))
        items.add(Card("Github\nhttps://github.com/uxhzbaz/c00Iapk"))

        items.add(Category(getString(R.string.about_open_source)))
        items.add(
            License(
                "coolapk-desktop",
                "coolapk-desktop",
                License.MIT,
                "https://github.com/coolapk-desktop/coolapk-desktop"
            )
        )
        items.add(Card("c001apk_next\n接口与功能借鉴致谢"))
        items.add(
            License(
                "kotlin",
                "JetBrains",
                License.APACHE_2,
                "https://github.com/JetBrains/kotlin"
            )
        )
        items.add(
            License(
                "kotlinx.coroutines",
                "JetBrains",
                License.APACHE_2,
                "https://github.com/Kotlin/kotlinx.coroutines"
            )
        )
        items.add(License("AndroidX", "Google", License.APACHE_2, "https://source.google.com"))
        items.add(
            License(
                "material-components-android",
                "Google",
                License.APACHE_2,
                "https://github.com/material-components/material-components-android"
            )
        )
        items.add(
            License(
                "RikkaX",
                "RikkaApps",
                License.MIT,
                "https://github.com/RikkaApps/RikkaX"
            )
        )
        items.add(
            License(
                "about-page",
                "drakeet",
                License.APACHE_2,
                "https://github.com/drakeet/about-page"
            )
        )
        items.add(
            License(
                "LSPosed",
                "LSPosed",
                License.GPL_V3,
                "https://github.com/LSPosed/LSPosed"
            )
        )
        items.add(
            License(
                "LibChecker",
                "LibChecker",
                License.APACHE_2,
                "https://github.com/LibChecker/LibChecker"
            )
        )
        items.add(
            License(
                "Hide-My-Applist",
                "Dr-TSNG",
                License.GPL_V3,
                "https://github.com/Dr-TSNG/Hide-My-Applist"
            )
        )
        items.add(License("okhttp", "square", License.APACHE_2, "https://github.com/square/okhttp"))
        items.add(
            License(
                "retrofit",
                "square",
                License.APACHE_2,
                "https://github.com/square/retrofit"
            )
        )
        items.add(
            License(
                "glide",
                "bumptech",
                License.APACHE_2,
                "https://github.com/bumptech/glide"
            )
        )
        items.add(
            License(
                "jBCrypt",
                "jeremyh",
                License.APACHE_2,
                "https://github.com/jeremyh/jBCrypt"
            )
        )
        items.add(
            License(
                "flexbox-layout",
                "google",
                License.APACHE_2,
                "https://github.com/google/flexbox-layout"
            )
        )
        items.add(
            License(
                "glide-transformations",
                "wasabeef",
                License.APACHE_2,
                "https://github.com/wasabeef/glide-transformations"
            )
        )
        items.add(License("jsoup", "jhy", License.MIT, "https://github.com/jhy/jsoup"))
        items.add(
            License(
                "NineGridImageView",
                "plain-dev",
                License.MIT,
                "https://github.com/plain-dev/NineGridImageView"
            )
        )
        items.add(
            License(
                "mojito",
                "mikaelzero",
                License.APACHE_2,
                "https://github.com/mikaelzero/mojito"
            )
        )
        items.add(
            License(
                "CircleIndicator",
                "ongakuer",
                License.APACHE_2,
                "https://github.com/ongakuer/CircleIndicator"
            )
        )
        items.add(
            License(
                "libraries",
                "zhaobozhen",
                License.MIT,
                "https://github.com/zhaobozhen/libraries"
            )
        )
        items.add(
            License(
                "dagger",
                "google",
                License.APACHE_2,
                "https://github.com/google/dagger"
            )
        )
        items.add(
            License(
                "SmoothInputLayout",
                "AlexMofer",
                License.APACHE_2,
                "https://github.com/AlexMofer/SmoothInputLayout"
            )
        )
        items.add(
            License(
                "gson",
                "google",
                License.APACHE_2,
                "https://github.com/google/gson"
            )
        )
        items.add(
            License(
                "appcenter-sdk-android",
                "microsoft",
                License.MIT,
                "https://github.com/microsoft/appcenter-sdk-android"
            )
        )
        items.add(
            License(
                "aliyun-oss-android-sdk",
                "aliyun",
                License.MIT,
                "https://github.com/aliyun/aliyun-oss-android-sdk"
            )
        )
        items.add(
            License(
                "AndroidUtilCode",
                "Blankj",
                License.APACHE_2,
                "https://github.com/Blankj/AndroidUtilCode"
            )
        )
        items.add(
            License(
                "leakcanary",
                "square",
                License.APACHE_2,
                "https://github.com/square/leakcanary"
            )
        )
        items.add(
            License(
                "ImmersionBar",
                "gyf-dev",
                License.APACHE_2,
                "https://github.com/gyf-dev/ImmersionBar"
            )
        )
        items.add(
            License(
                "sketch",
                "panpf",
                License.APACHE_2,
                "https://github.com/panpf/sketch"
            )
        )
        items.add(
            License(
                "Gramophone",
                "AkaneFoundation",
                License.GPL_V3,
                "https://github.com/AkaneFoundation/Gramophone"
            )
        )
        items.add(
            License(
                "CustomHorizontalScrollView",
                "SpiritCroc",
                License.GPL_V3,
                "https://github.com/SpiritCroc"
            )
        )
        items.add(
            License(
                "checkable-chip-view",
                "okdroid",
                License.APACHE_2,
                "https://github.com/okdroid/checkable-chip-view"
            )
        )
        items.add(
            License(
                "views-widgets-samples",
                "android",
                License.APACHE_2,
                "https://github.com/android/views-widgets-samples"
            )
        )

    }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.left_in, R.anim.right_out)
    }

}
