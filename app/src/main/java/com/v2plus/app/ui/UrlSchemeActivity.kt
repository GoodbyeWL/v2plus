package com.v2plus.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.lifecycle.lifecycleScope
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

        try {
            intent.apply {
                if (action == Intent.ACTION_SEND) {
                    if ("text/plain" == type) {
                        intent.getStringExtra(Intent.EXTRA_TEXT)?.let {
                            parseUri(it, null)
                        }
                    }
                } else if (action == Intent.ACTION_VIEW) {
                    when (data?.host) {
                        "install-config" -> {
                            val uri: Uri? = intent.data
                            val shareUrl = uri?.getQueryParameter("url").orEmpty()
                            parseUri(shareUrl, uri?.fragment)
                        }

                        "install-sub" -> {
                            val uri: Uri? = intent.data
                            val shareUrl = uri?.getQueryParameter("url").orEmpty()
                            parseUri(shareUrl, uri?.fragment)
                        }

                        "import" -> {
                            val uri: Uri? = intent.data
                            val shareUrl = extractImportPayload(uri)
                            parseUri(shareUrl, uri?.fragment)
                        }

                        else -> {
                            toastError(R.string.toast_failure)
                        }
                    }
                }
            }

            startActivity(Intent(this, MainActivity::class.java))
            finish()
        } catch (e: Exception) {
            Log.e(AppConfig.TAG, "Error processing URL scheme", e)
        }
    }

    private fun parseUri(uriString: String?, fragment: String?) {
        if (uriString.isNullOrEmpty()) {
            return
        }
        Log.i(AppConfig.TAG, uriString)

        var decodedUrl = URLDecoder.decode(uriString, "UTF-8")
        val uri = Uri.parse(decodedUrl)
        if (uri != null) {
            if (uri.fragment.isNullOrEmpty() && !fragment.isNullOrEmpty()) {
                decodedUrl += "#${fragment}"
            }
            Log.i(AppConfig.TAG, decodedUrl)
            lifecycleScope.launch(Dispatchers.IO) {
                val importResult = AngConfigManager.importBatchConfig(this@UrlSchemeActivity, decodedUrl, "", false)
                withContext(Dispatchers.Main) {
                    val detail = AngConfigManager.describeImportResult(this@UrlSchemeActivity, importResult)
                    when {
                        detail != null -> toast(detail)
                        importResult.loadedProfileCount > 0 || importResult.subscriptionCount > 0 ->
                            toast(R.string.import_subscription_success)
                        else -> toastError(R.string.import_subscription_failure)
                    }
                }
            }
        }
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
