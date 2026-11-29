package com.v2plus.app.ui

import android.os.Bundle
import android.text.TextUtils
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.v2plus.app.AppConfig
import com.v2plus.app.R
import com.v2plus.app.databinding.ActivitySubEditBinding
import com.v2plus.app.dto.SubscriptionItem
import com.v2plus.app.extension.toast
import com.v2plus.app.extension.toastSuccess
import com.v2plus.app.dto.SubscriptionCache
import com.v2plus.app.handler.AngConfigManager
import com.v2plus.app.handler.MmkvManager
import com.v2plus.app.handler.SettingsChangeManager
import com.v2plus.app.handler.SettingsManager
import com.v2plus.app.util.MessageUtil
import com.v2plus.app.util.Utils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SubEditActivity : BaseActivity() {
    private val binding by lazy { ActivitySubEditBinding.inflate(layoutInflater) }

    private var del_config: MenuItem? = null
    private var save_config: MenuItem? = null

    private val editSubId by lazy { intent.getStringExtra("subId").orEmpty() }
    /** Persisted id after the first save (new subscriptions). */
    private var effectiveSubId: String = ""
    private var isSaving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentViewWithToolbar(binding.root, showHomeAsUp = true, title = getString(R.string.title_sub_setting))

        SettingsChangeManager.makeSetupGroupTab()
        effectiveSubId = editSubId
        if (editSubId == AppConfig.UNASSIGNED_SUBSCRIPTION_LIST_ID) {
            toast(R.string.sub_unassigned_cannot_edit)
            finish()
            return
        }
        val subItem = MmkvManager.decodeSubscription(editSubId)
        if (subItem != null) {
            bindingServer(subItem)
        } else {
            clearServer()
        }
    }

    private fun bindingServer(subItem: SubscriptionItem): Boolean {
        binding.etRemarks.text = Utils.getEditable(subItem.remarks)
        binding.etGroup.text = Utils.getEditable(subItem.group)
        binding.etUrl.text = Utils.getEditable(subItem.url)
        binding.etUserAgent.text = Utils.getEditable(subItem.userAgent)
        binding.etFilter.text = Utils.getEditable(subItem.filter)
        binding.chkEnable.isChecked = subItem.enabled
        binding.autoUpdateCheck.isChecked = subItem.autoUpdate
        binding.allowInsecureUrl.isChecked = subItem.allowInsecureUrl
        binding.etPreProfile.text = Utils.getEditable(subItem.prevProfile)
        binding.etNextProfile.text = Utils.getEditable(subItem.nextProfile)
        return true
    }

    private fun clearServer(): Boolean {
        binding.etRemarks.text = null
        binding.etGroup.text = null
        binding.etUrl.text = null
        binding.etFilter.text = null
        binding.chkEnable.isChecked = true
        binding.etPreProfile.text = null
        binding.etNextProfile.text = null
        return true
    }

    private fun saveServer(): Boolean {
        if (isSaving) {
            return false
        }

        val previous = effectiveSubId.takeIf { it.isNotBlank() }?.let { MmkvManager.decodeSubscription(it) }
        val subItem = previous?.copy() ?: SubscriptionItem()

        subItem.remarks = binding.etRemarks.text.toString()
        subItem.group = binding.etGroup.text.toString()
        subItem.url = binding.etUrl.text.toString()
        subItem.userAgent = binding.etUserAgent.text.toString()
        subItem.filter = binding.etFilter.text.toString()
        subItem.enabled = binding.chkEnable.isChecked
        subItem.autoUpdate = binding.autoUpdateCheck.isChecked
        subItem.prevProfile = binding.etPreProfile.text.toString()
        subItem.nextProfile = binding.etNextProfile.text.toString()
        subItem.allowInsecureUrl = binding.allowInsecureUrl.isChecked

        if (TextUtils.isEmpty(subItem.remarks)) {
            toast(R.string.sub_setting_remarks)
            return false
        }
        if (subItem.url.isNotEmpty()) {
            if (!Utils.isValidUrl(subItem.url)) {
                toast(R.string.toast_invalid_url)
                return false
            }

            if (!Utils.isValidSubUrl(subItem.url)) {
                toast(R.string.toast_insecure_url_protocol)
                if (!subItem.allowInsecureUrl) {
                    return false
                }
            }
        }

        val urlChanged = previous == null || previous.url != subItem.url
        val shouldFetch = subItem.url.isNotBlank() && subItem.enabled && (previous == null || urlChanged)

        isSaving = true
        save_config?.isEnabled = false
        showLoading()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val subId = MmkvManager.encodeSubscription(effectiveSubId, subItem)
                effectiveSubId = subId
                if (shouldFetch) {
                    AngConfigManager.updateConfigViaSub(SubscriptionCache(subId, subItem))
                    MmkvManager.ensureValidSelectedServer()
                }
                MessageUtil.sendMsg2UI(this@SubEditActivity, AppConfig.MSG_RELOAD_SERVER_LIST, "")
                withContext(Dispatchers.Main) {
                    hideLoading()
                    toastSuccess(R.string.toast_success)
                    finish()
                }
            } finally {
                withContext(Dispatchers.Main) {
                    isSaving = false
                    save_config?.isEnabled = true
                }
            }
        }
        return true
    }

    private fun deleteServer(): Boolean {
        val subId = effectiveSubId.ifBlank { editSubId }
        if (subId.isNotEmpty()) {
            if (MmkvManager.decodeSettingsBool(AppConfig.PREF_CONFIRM_REMOVE)) {
                AlertDialog.Builder(this).setMessage(R.string.del_config_comfirm)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        lifecycleScope.launch(Dispatchers.IO) {
                            SettingsManager.removeSubscriptionWithDefault(subId)
                            MessageUtil.sendMsg2UI(this@SubEditActivity, AppConfig.MSG_RELOAD_SERVER_LIST, "")
                            launch(Dispatchers.Main) {
                                finish()
                            }
                        }
                    }
                    .setNegativeButton(android.R.string.cancel) { _, _ -> Unit }
                    .show()
            } else {
                lifecycleScope.launch(Dispatchers.IO) {
                    SettingsManager.removeSubscriptionWithDefault(subId)
                    launch(Dispatchers.Main) {
                        finish()
                    }
                }
            }
        }
        return true
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.action_server, menu)
        del_config = menu.findItem(R.id.del_config)
        save_config = menu.findItem(R.id.save_config)
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem) = when (item.itemId) {
        R.id.del_config -> {
            deleteServer()
            true
        }

        R.id.save_config -> {
            saveServer()
            true
        }

        else -> super.onOptionsItemSelected(item)
    }
}