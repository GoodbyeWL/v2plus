package com.v2plus.app.ui

import android.content.Intent
import android.os.Bundle
import com.v2plus.app.R
import com.v2plus.app.extension.toastError
import com.v2plus.app.extension.toastSuccess
import com.v2plus.app.handler.AngConfigManager

class ScScannerActivity : HelperBaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_none)
        importQRcode()
    }

    private fun importQRcode() {
        launchQRCodeScanner { scanResult ->
            if (scanResult != null) {
                val importResult = AngConfigManager.importBatchConfig(this, scanResult, "", false)

                val detail = AngConfigManager.describeImportResult(this, importResult)
                when {
                    detail != null -> toastSuccess(detail)
                    importResult.loadedProfileCount > 0 || importResult.subscriptionCount > 0 ->
                        toastSuccess(R.string.toast_success)
                    else -> toastError(R.string.toast_failure)
                }

                startActivity(Intent(this, MainActivity::class.java))
            }
            finish()
        }
    }
}