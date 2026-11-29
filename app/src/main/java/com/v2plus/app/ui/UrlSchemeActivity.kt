package com.v2plus.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import com.v2plus.app.AngApplication
import com.v2plus.app.AppConfig
import com.v2plus.app.R
import com.v2plus.app.databinding.ActivityLogcatBinding
import com.v2plus.app.extension.toast
import com.v2plus.app.extension.toastError
import com.v2plus.app.handler.AngConfigManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URLDecoder

class UrlSchemeActivity : BaseActivity() {
    private val binding by lazy { ActivityLogcatBinding.inflate(layoutInflater) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        val importPayload = try {
            extractImportFromIntent(intent)
        } catch (e: Exception) {
            Log.e(AppConfig.TAG, "Error processing URL scheme", e)
            null
        }

        if (importPayload == null || importPayload.first.isBlank()) {
            toastError(R.string.toast_failure)
            openMainAndFinish()
            return
        }

        val payloadText = importPayload.first
        showLoading()
        AngApplication.application.applicationScope.launch(Dispatchers.IO) {
            val importResult = AngConfigManager.importBatchConfig(
                AngApplication.application,
                payloadText,
                "",
                false,
            )
            withContext(Dispatchers.Main) {
                hideLoading()
                val detail = AngConfigManager.describeImportResult(this@UrlSchemeActivity, importResult)
                when {
                    detail != null -> toast(detail)
                    importResult.loadedProfileCount > 0 || importResult.subscriptionCount > 0 ->
                        toast(R.string.import_subscription_success)
                    else -> toastError(R.string.import_subscription_failure)
                }
                openMainAndFinish()
            }
        }
    }

    private fun openMainAndFinish() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun extractImportFromIntent(intent: Intent): Pair<String, String?>? {
        if (intent.action == Intent.ACTION_SEND && "text/plain" == intent.type) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
            return preparePayload(text, null)
        }
        if (intent.action != Intent.ACTION_VIEW) {
            return null
        }
        val uri = intent.data ?: return null
        return when (uri.host) {
            "install-config", "install-sub" -> {
                val shareUrl = uri.getQueryParameter("url").orEmpty()
                preparePayload(shareUrl, uri.fragment)
            }
            "import" -> preparePayload(extractImportPayload(uri), uri.fragment)
            else -> null
        }
    }

    private fun preparePayload(uriString: String, fragment: String?): Pair<String, String?>? {
        if (uriString.isEmpty()) return null
        Log.i(AppConfig.TAG, uriString)
        var decodedUrl = URLDecoder.decode(uriString, "UTF-8")
        val uri = Uri.parse(decodedUrl)
        if (uri.fragment.isNullOrEmpty() && !fragment.isNullOrEmpty()) {
            decodedUrl += "#$fragment"
        }
        Log.i(AppConfig.TAG, decodedUrl)
        return decodedUrl to fragment
    }

    private fun extractImportPayload(uri: Uri?): String {
        if (uri == null) return ""
        val queryUrl = uri.getQueryParameter("url")
        if (!queryUrl.isNullOrBlank()) return queryUrl
        val full = uri.toString()
        val prefix = "v2plus://import/"
        if (full.startsWith(prefix) && full.length > prefix.length) {
            return full.substring(prefix.length)
        }
        val path = uri.encodedPath?.trimStart('/')
        if (!path.isNullOrBlank()) return path
        val ssp = uri.encodedSchemeSpecificPart?.removePrefix("//import/")?.removePrefix("import/")
        return ssp ?: ""
    }
}