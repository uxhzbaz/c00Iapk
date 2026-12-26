package com.example.c001apk.ui.settings

import android.annotation.SuppressLint
import android.content.DialogInterface
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.format.Formatter
import android.util.TypedValue
import android.view.LayoutInflater
import android.widget.Toast
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.graphics.ColorUtils
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.c001apk.util.WebDavManager
import com.example.c001apk.ui.discover.CatalogActivity
import com.example.c001apk.ui.account.AccountCenterActivity
import androidx.preference.Preference
import androidx.preference.PreferenceDataStore
import androidx.preference.PreferenceFragmentCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.c001apk.BuildConfig
import com.example.c001apk.R
import com.example.c001apk.util.AppDataManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.c001apk.ui.blacklist.BlackListActivity
import com.example.c001apk.ui.main.MainActivity
import com.example.c001apk.ui.others.AboutActivity
import com.example.c001apk.ui.settings.params.ParamsActivity
import com.example.c001apk.util.CacheDataManager
import com.example.c001apk.util.IntentUtil
import com.example.c001apk.util.PrefManager
import com.example.c001apk.util.TokenDeviceUtils.getDeviceCode
import com.example.c001apk.util.TokenDeviceUtils.randHexString
import com.example.c001apk.util.doOnMainThreadIdle
import com.example.c001apk.util.setBottomPaddingSpace
import com.google.android.material.color.MaterialColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import rikka.core.util.ResourceUtils
import rikka.material.preference.MaterialSwitchPreference
import rikka.preference.SimpleMenuPreference

class SettingsPreferenceFragment : PreferenceFragmentCompat() {

    private var backupPassword: String? = null

    private val backupSAFLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            uri ?: return@registerForActivityResult
            val ok = AppDataManager.backup(requireContext(), uri, backupPassword)
            Toast.makeText(requireContext(), if (ok) "备份成功" else "备份失败：" + WebDavManager.lastError, Toast.LENGTH_LONG).show()
        }

    private val restoreSAFLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri ?: return@registerForActivityResult
            val view = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_restore_options, null, false)
            val editText: EditText = view.findViewById(R.id.editText)
            val overrideModel: android.widget.CheckBox = view.findViewById(R.id.overrideModel)
            editText.hint = "若备份加密，请输入密码"
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("确定恢复数据？")
                .setMessage("覆盖当前数据")
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    val ok = AppDataManager.restore(
                        requireContext(), uri, editText.text.toString().ifBlank { null },
                        !overrideModel.isChecked
                    )
                    if (ok) {
                        AppDataManager.restartApp(requireContext())
                    } else {
                        Toast.makeText(requireContext(), "恢复失败：" + AppDataManager.lastError, Toast.LENGTH_LONG).show()
                    }
                }
                .show()
        }

    override fun onCreateRecyclerView(
        inflater: LayoutInflater,
        parent: ViewGroup,
        savedInstanceState: Bundle?
    ): RecyclerView {
        val recyclerView =
            super.onCreateRecyclerView(inflater, parent, savedInstanceState)
        recyclerView.apply {

            isVerticalScrollBarEnabled = false

            addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                    super.onScrolled(recyclerView, dx, dy)
                    if (dy > 0) {
                        (activity as? MainActivity)?.hideNavigationView()
                    } else if (dy < 0) {
                        (activity as? MainActivity)?.showNavigationView()
                    }
                }
            })

            doOnMainThreadIdle {
                recyclerView.setBottomPaddingSpace()
            }

        }
        return recyclerView
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setDivider(resources.getDrawable(R.drawable.divider, requireContext().theme))
    }

    class SettingsPreferenceDataStore : PreferenceDataStore() {
        override fun getString(key: String?, defValue: String?): String {
            return when (key) {
                "darkTheme" -> PrefManager.darkTheme.toString()
                "themeColor" -> PrefManager.themeColor
                else -> throw IllegalArgumentException("Invalid key: $key")
            }
        }

        override fun putString(key: String?, value: String?) {
            when (key) {
                "darkTheme" -> PrefManager.darkTheme = value?.toInt() ?: 0
                "themeColor" -> PrefManager.themeColor = value ?: "MATERIAL_DEFAULT"
                else -> throw IllegalArgumentException("Invalid key: $key")
            }
        }

        override fun getBoolean(key: String?, defValue: Boolean): Boolean {
            return when (key) {
                "blackDarkTheme" -> PrefManager.blackDarkTheme
                "followSystemAccent" -> PrefManager.followSystemAccent
                "showEmoji" -> PrefManager.showEmoji
                "customToken" -> PrefManager.customToken
                "isRecordHistory" -> PrefManager.isRecordHistory
                "isIconMiniCard" -> PrefManager.isIconMiniCard
                "isOpenLinkOutside" -> PrefManager.isOpenLinkOutside
                "paramDump" -> PrefManager.paramDump
                "isColorFilter" -> PrefManager.isColorFilter
                "isCheckUpdate" -> PrefManager.isCheckUpdate
                else -> throw IllegalArgumentException("Invalid key: $key")
            }
        }

        override fun putBoolean(key: String?, value: Boolean) {
            when (key) {
                "blackDarkTheme" -> PrefManager.blackDarkTheme = value
                "followSystemAccent" -> PrefManager.followSystemAccent = value
                "showEmoji" -> PrefManager.showEmoji = value
                "customToken" -> PrefManager.customToken = value
                "isRecordHistory" -> PrefManager.isRecordHistory = value
                "isIconMiniCard" -> PrefManager.isIconMiniCard = value
                "isOpenLinkOutside" -> PrefManager.isOpenLinkOutside = value
                "paramDump" -> PrefManager.paramDump = value
                "isColorFilter" -> PrefManager.isColorFilter = value
                "isCheckUpdate" -> PrefManager.isCheckUpdate = value
                else -> throw IllegalArgumentException("Invalid key: $key")
            }
        }
    }

    @SuppressLint("SetTextI18n", "InflateParams")
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.preferenceDataStore = SettingsPreferenceDataStore()
        setPreferencesFromResource(R.xml.settings, rootKey)

        findPreference<SimpleMenuPreference>("darkTheme")?.setOnPreferenceChangeListener { _, newValue ->
            val newMode = (newValue as String).toInt()
            if (PrefManager.darkTheme != newMode) {
                AppCompatDelegate.setDefaultNightMode(newMode)
            }
            true
        }

        findPreference<MaterialSwitchPreference>("blackDarkTheme")?.setOnPreferenceChangeListener { _, _ ->
            if (ResourceUtils.isNightMode(requireContext().resources.configuration))
                activity?.recreate()
            true
        }

        findPreference<MaterialSwitchPreference>("followSystemAccent")?.setOnPreferenceChangeListener { _, _ ->
            activity?.recreate()
            true
        }

        findPreference<SimpleMenuPreference>("themeColor")?.setOnPreferenceChangeListener { _, _ ->
            activity?.recreate()
            true
        }

        findPreference<MaterialSwitchPreference>("showEmoji")?.setOnPreferenceChangeListener { _, _ ->
            activity?.recreate()
            true
        }

        findPreference<Preference>("developerWorks")?.setOnPreferenceClickListener {
            val input = EditText(requireContext()).apply {
                hint = "开发者名称"
                setSingleLine()
            }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("开发者作品")
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("查找") { _, _ ->
                    val name = input.text.toString().trim()
                    if (name.isNotEmpty()) {
                        IntentUtil.startActivity<CatalogActivity>(requireContext()) {
                            putExtra("mode", "developer")
                            putExtra("developer", name)
                        }
                    }
                }
                .show()
            true
        }
        listOf(
            "accountCenter" to "account",
            "downloadManage" to "downloads",
            "startupShortcuts" to "settings",
            "diagnostics" to "diagnostics"
        ).forEach { (key, tab) ->
            findPreference<Preference>(key)?.setOnPreferenceClickListener {
                IntentUtil.startActivity<AccountCenterActivity>(requireContext()) {
                    putExtra("tab", tab)
                }
                true
            }
        }
        findPreference<Preference>("about")?.summary =
            "${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})"
        findPreference<Preference>("about")?.setOnPreferenceClickListener {
            IntentUtil.startActivity<AboutActivity>(requireContext()) {}
            true
        }

        findPreference<Preference>("params")?.setOnPreferenceClickListener {
            IntentUtil.startActivity<ParamsActivity>(requireContext()) {}
            true
        }

        findPreference<Preference>("szlmId")?.setOnPreferenceClickListener {
            val view = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_x_app_token, null, false)
            val editText: EditText = view.findViewById(R.id.editText)
            editText.highlightColor = ColorUtils.setAlphaComponent(
                MaterialColors.getColor(
                    requireContext(),
                    com.google.android.material.R.attr.colorPrimaryDark,
                    0
                ), 128
            )
            editText.setText(PrefManager.SZLMID)
            MaterialAlertDialogBuilder(requireContext()).apply {
                setView(view)
                setTitle(requireContext().getString(R.string.szlmId))
                setNegativeButton(android.R.string.cancel, null)
                setPositiveButton(android.R.string.ok) { _, _ ->
                    PrefManager.SZLMID = editText.text.toString()
                    PrefManager.xAppDevice = getDeviceCode(false)
                }
                if (BuildConfig.DEBUG) {
                    setNeutralButton(R.string.random_value) { _, _ ->
                        PrefManager.SZLMID = randHexString(16)
                        PrefManager.xAppDevice = getDeviceCode(false)
                    }
                }
            }.create().apply {
                window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
                editText.requestFocus()
            }.show()
            true
        }

        findPreference<Preference>("userBlackList")?.setOnPreferenceClickListener {
            IntentUtil.startActivity<BlackListActivity>(requireContext()) {
                putExtra("type", "user")
            }
            true
        }

        findPreference<Preference>("topicBlackList")?.setOnPreferenceClickListener {
            IntentUtil.startActivity<BlackListActivity>(requireContext()) {
                putExtra("type", "topic")
            }
            true
        }

        findPreference<Preference>("fontScale")?.setOnPreferenceClickListener {
            val view = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_font_scale, null, false)
            val slider: Slider = view.findViewById(R.id.slider)
            val fontScale: TextView = view.findViewById(R.id.fontScale)
            slider.apply {
                valueFrom = 0.80f
                valueTo = 1.30f
                value = PrefManager.FONTSCALE.toFloat()
                setLabelFormatter { value ->
                    String.format("%.2f", value)
                }
            }
            slider.addOnChangeListener { _, value, _ ->
                fontScale.text = "字体大小: ${String.format("%.2f", value)}"
                fontScale.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f * value)
            }
            fontScale.text = "字体大小: ${PrefManager.FONTSCALE}"
            fontScale.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f * PrefManager.FONTSCALE.toFloat())
            MaterialAlertDialogBuilder(requireContext()).apply {
                setView(view)
                setTitle(R.string.font_scale)
                setNegativeButton(android.R.string.cancel, null)
                setNeutralButton("重置") { _, _ ->
                    PrefManager.FONTSCALE = "1.00"
                    (requireActivity() as? MainActivity)?.recreate()
                }
                setPositiveButton(android.R.string.ok) { _, _ ->
                    PrefManager.FONTSCALE = String.format("%.2f", slider.value)
                    (requireActivity() as? MainActivity)?.recreate()
                }
                show()
            }
            true
        }

        findPreference<Preference>("clearCache")?.apply {
            summary = CacheDataManager.getTotalCacheSize(requireContext())
            setOnPreferenceClickListener {
                val currentSize = CacheDataManager.getTotalCacheSize(requireContext())
                summary = currentSize
                MaterialAlertDialogBuilder(requireContext()).apply {
                    setTitle("确定清除缓存吗？")
                    setMessage("当前缓存$currentSize")
                    setNegativeButton(android.R.string.cancel, null)
                    setPositiveButton(android.R.string.ok) { _, _ ->
                        CacheDataManager.clearAllCache(requireContext())
                        summary = "刚刚清理"
                    }
                    show()
                }
                true
            }
        }

        findPreference<Preference>("backupData")?.setOnPreferenceClickListener {
            val view = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_x_app_token, null, false)
            val editText: EditText = view.findViewById(R.id.editText)
            editText.hint = "备份密码(留空则不加密)"
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("备份数据")
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    backupPassword = editText.text.toString().ifBlank { null }
                    val date = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    runCatching {
                        backupSAFLauncher.launch("c00Iapk_backup_$date.zip")
                    }.onFailure {
                        Toast.makeText(requireContext(), "备份失败", Toast.LENGTH_SHORT).show()
                    }
                }
                .show()
            true
        }

        findPreference<Preference>("restoreData")?.setOnPreferenceClickListener {
            runCatching {
                restoreSAFLauncher.launch("application/zip")
            }.onFailure {
                Toast.makeText(requireContext(), "恢复失败", Toast.LENGTH_SHORT).show()
            }
            true
        }

        findPreference<Preference>("webdavConfig")?.setOnPreferenceClickListener {
            val view = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_webdav_config, null, false)
            val editUrl: EditText = view.findViewById(R.id.editUrl)
            val editUser: EditText = view.findViewById(R.id.editUser)
            val editPass: EditText = view.findViewById(R.id.editPass)
            editUrl.setText(PrefManager.webdavUrl)
            editUser.setText(PrefManager.webdavUser)
            editPass.setText(PrefManager.webdavPass)
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.webdav_config)
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    PrefManager.webdavUrl = editUrl.text.toString().trim()
                    PrefManager.webdavUser = editUser.text.toString().trim()
                    PrefManager.webdavPass = editPass.text.toString()
                }
                .show()
            true
        }

        findPreference<Preference>("webdavBackup")?.setOnPreferenceClickListener {
            if (PrefManager.webdavUrl.isEmpty()) {
                Toast.makeText(requireContext(), "请先配置 WebDAV", Toast.LENGTH_SHORT).show()
                return@setOnPreferenceClickListener true
            }
            val view = LayoutInflater.from(requireContext())
                .inflate(R.layout.item_x_app_token, null, false)
            val editText: EditText = view.findViewById(R.id.editText)
            editText.hint = "备份密码(留空则不加密)"
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.webdav_backup)
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    val password = editText.text.toString().ifBlank { null }
                    lifecycleScope.launch(Dispatchers.IO) {
                        val ok = WebDavManager.upload(requireContext(), password)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(requireContext(), if (ok) "备份成功" else "备份失败", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                .show()
            true
        }

        findPreference<Preference>("webdavRestore")?.setOnPreferenceClickListener {
            if (PrefManager.webdavUrl.isEmpty()) {
                Toast.makeText(requireContext(), "请先配置 WebDAV", Toast.LENGTH_SHORT).show()
                return@setOnPreferenceClickListener true
            }
            lifecycleScope.launch(Dispatchers.IO) {
                val files = WebDavManager.listBackups().toMutableList()
                withContext(Dispatchers.Main) {
                    if (files.isEmpty()) {
                        Toast.makeText(requireContext(), "未找到备份文件", Toast.LENGTH_SHORT).show()
                        return@withContext
                    }
                    showRestoreListDialog(files)
                }
            }
            true
        }

        findPreference<Preference>("imageQuality")?.setOnPreferenceClickListener {
            MaterialAlertDialogBuilder(requireContext()).apply {
                setTitle("图片画质")
                val items = arrayOf("网络自适应", "原图", "普清")
                val index = when (PrefManager.imageQuality) {
                    "auto" -> 0
                    "origin" -> 1
                    else -> 2
                }
                setSingleChoiceItems(
                    items,
                    index
                ) { dialog: DialogInterface, position: Int ->
                    when (position) {
                        0 -> PrefManager.imageQuality = "auto"

                        1 -> PrefManager.imageQuality = "origin"

                        2 -> PrefManager.imageQuality = "thumbnail"
                    }
                    dialog.dismiss()
                }
                show()
            }
            true
        }

        findPreference<MaterialSwitchPreference>("isColorFilter")?.setOnPreferenceChangeListener { _, _ ->
            if (ResourceUtils.isNightMode(requireContext().resources.configuration))
                activity?.recreate()
            true
        }

        findPreference<Preference>("uploadAppList")?.apply {
            updateUploadAppListSummary(this)
            setOnPreferenceClickListener {
                showUploadAppListDialog(this)
                true
            }
        }

    }

    private fun updateUploadAppListSummary(pref: Preference) {
        val n = PrefManager.uploadAppWhitelist.size
        pref.summary = if (n == 0) "未允许任何应用（不上传安装列表）" else "已允许 $n 个应用"
    }

    private fun showUploadAppListDialog(pref: Preference) {
        val ctx = requireContext()
        lifecycleScope.launch(Dispatchers.IO) {
            val pm = ctx.packageManager
            val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .filter {
                    (it.flags and ApplicationInfo.FLAG_SYSTEM) != ApplicationInfo.FLAG_SYSTEM
                        && it.packageName != "com.example.c001apk"
                }
                .map { it.packageName to pm.getApplicationLabel(it).toString() }
                .sortedBy { it.second.lowercase() }
            withContext(Dispatchers.Main) {
                if (!isAdded) return@withContext
                if (apps.isEmpty()) {
                    Toast.makeText(ctx, "未找到可设置的应用", Toast.LENGTH_SHORT).show()
                    return@withContext
                }
                val selected = PrefManager.uploadAppWhitelist.toMutableSet()
                var shown = apps
                val listView = ListView(ctx).apply {
                    choiceMode = ListView.CHOICE_MODE_MULTIPLE
                }
                fun refresh() {
                    listView.adapter = ArrayAdapter(
                        ctx, android.R.layout.simple_list_item_multiple_choice,
                        shown.map { it.second }
                    )
                    shown.forEachIndexed { i, app ->
                        listView.setItemChecked(i, app.first in selected)
                    }
                }
                listView.setOnItemClickListener { _, _, position, _ ->
                    val pkg = shown[position].first
                    if (listView.isItemChecked(position)) selected.add(pkg)
                    else selected.remove(pkg)
                }
                val search = EditText(ctx).apply {
                    hint = "搜索应用名或包名"
                    setSingleLine(true)
                }
                search.addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                        val q = s?.toString()?.trim()?.lowercase().orEmpty()
                        shown = if (q.isEmpty()) apps else apps.filter {
                            it.second.lowercase().contains(q) || it.first.lowercase().contains(q)
                        }
                        refresh()
                    }
                    override fun afterTextChanged(s: android.text.Editable?) {}
                })
                val row = android.widget.LinearLayout(ctx).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    addView(android.widget.Button(ctx).apply {
                        text = "全选"
                        setOnClickListener {
                            shown.forEach { selected.add(it.first) }
                            refresh()
                        }
                    })
                    addView(android.widget.Button(ctx).apply {
                        text = "全不选"
                        setOnClickListener {
                            shown.forEach { selected.remove(it.first) }
                            refresh()
                        }
                    })
                }
                val container = android.widget.LinearLayout(ctx).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                    setPadding(48, 16, 48, 0)
                    addView(search)
                    addView(row)
                    addView(listView)
                }
                refresh()
                MaterialAlertDialogBuilder(ctx)
                    .setTitle(R.string.upload_app_list)
                    .setView(container)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        PrefManager.uploadAppWhitelist = selected
                        updateUploadAppListSummary(pref)
                    }
                    .show()
            }
        }
    }

    private fun showRestoreListDialog(files: MutableList<WebDavManager.BackupFile>) {
        lateinit var dialog: androidx.appcompat.app.AlertDialog
        val adapter = object : ArrayAdapter<WebDavManager.BackupFile>(requireContext(), 0, files) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = convertView
                    ?: LayoutInflater.from(context).inflate(R.layout.item_webdav_backup, parent, false)
                val file = getItem(position)!!
                view.findViewById<TextView>(R.id.name).text = file.name
                view.findViewById<TextView>(R.id.size).text =
                    Formatter.formatShortFileSize(requireContext(), file.size)
                view.findViewById<View>(R.id.delete).setOnClickListener {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("删除该备份？")
                        .setMessage(file.name)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(android.R.string.ok) { _, _ ->
                            lifecycleScope.launch(Dispatchers.IO) {
                                val ok = WebDavManager.delete(file.name)
                                withContext(Dispatchers.Main) {
                                    if (ok) {
                                        files.remove(file)
                                        notifyDataSetChanged()
                                        if (files.isEmpty()) dialog.dismiss()
                                    } else {
                                        Toast.makeText(requireContext(), "删除失败：" + WebDavManager.lastError, Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        }
                        .show()
                }
                view.setOnClickListener { confirmRestore(file.name) }
                return view
            }
        }
        dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("选择要恢复的备份")
            .setView(ListView(requireContext()).apply { this.adapter = adapter })
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmRestore(name: String) {
    val pv = LayoutInflater.from(requireContext())
        .inflate(R.layout.item_restore_options, null, false)
    val pEdit: EditText = pv.findViewById(R.id.editText)
    val overrideModel: android.widget.CheckBox = pv.findViewById(R.id.overrideModel)
    pEdit.hint = "若备份加密，请输入密码"
    MaterialAlertDialogBuilder(requireContext())
        .setTitle("确定恢复数据？")
        .setMessage("覆盖当前数据")
        .setView(pv)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(android.R.string.ok) { _, _ ->
            val password = pEdit.text.toString().ifBlank { null }
            val keepModel = !overrideModel.isChecked
            lifecycleScope.launch(Dispatchers.IO) {
                val ok = WebDavManager.download(requireContext(), name, password, keepModel)
                withContext(Dispatchers.Main) {
                    if (ok) AppDataManager.restartApp(requireContext())
                    else Toast.makeText(requireContext(), "恢复失败：" + WebDavManager.lastError, Toast.LENGTH_LONG).show()
                }
            }
        }
        .show()
}

}
