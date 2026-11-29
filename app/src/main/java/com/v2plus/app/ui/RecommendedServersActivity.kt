package com.v2plus.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.v2plus.app.R
import com.v2plus.app.databinding.ActivityRecommendedServersBinding
import com.v2plus.app.databinding.ItemRecommendedServerBinding
import com.v2plus.app.handler.AngConfigManager
import com.v2plus.app.handler.CustomizationManager
import com.v2plus.app.extension.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RecommendedServersActivity : BaseActivity() {
    private val binding by lazy { ActivityRecommendedServersBinding.inflate(layoutInflater) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentViewWithToolbar(binding.root, showHomeAsUp = true, title = getString(R.string.recommended_servers))
        
        setupRecyclerView()
        applyCardStyles()
    }

    private fun setupRecyclerView() {
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = RecommendedServersAdapter()
    }
    
    private fun applyCardStyles() {
        binding.recyclerView.postDelayed({
            for (i in 0 until binding.recyclerView.childCount) {
                val card = binding.recyclerView.getChildAt(i)
                CustomizationManager.applyCardStyle(card)
            }
        }, 100)
    }

    inner class RecommendedServersAdapter : RecyclerView.Adapter<RecommendedServersAdapter.ViewHolder>() {
        private val servers = listOf(
            RecommendedServer(
                name = "ByeWhiteLists 2",
                description = "Бесплатные серверы для обхода блокировок",
                telegramUrl = "https://t.me/ByeWhiteLists2",
                subscriptionUrl = "https://raw.githubusercontent.com/ByeWhiteLists/ByeWhiteLists2/refs/heads/main/ByeWhiteLists2.txt"
            ),
            RecommendedServer(
                name = "EtoNeYa",
                description = "Бесплатные серверы для обхода блокировок",
                telegramUrl = "https://t.me/YoutubeUnBlockRu",
                subscriptionUrl = "https://alley.serv00.net/1"
            ),
            RecommendedServer(
                name = "#РКП",
                description = "Бесплатные серверы для обхода блокировок",
                telegramUrl = "https://t.me/RKP_channel",
                subscriptionUrl = "https://gitverse.ru/api/repos/RKP_channel/RKP_bypass_configs/raw/branch/master/whitelist.txt"
            )
        )

        inner class ViewHolder(private val binding: ItemRecommendedServerBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(server: RecommendedServer) {
                binding.tvServerName.text = server.name
                binding.tvServerDescription.text = server.description
                
                // Apply theme styles to buttons
                CustomizationManager.applyButtonStyle(binding.btnTelegram, false)
                CustomizationManager.applyButtonStyle(binding.btnAddSubscription, true)
                
                binding.btnTelegram.setOnClickListener {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(server.telegramUrl))
                    startActivity(intent)
                }
                
                binding.btnAddSubscription.setOnClickListener {
                    addSubscription(server.subscriptionUrl, server.name)
                }
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val binding = ItemRecommendedServerBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return ViewHolder(binding)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            holder.bind(servers[position])
        }

        override fun getItemCount(): Int = servers.size
    }

    private fun addSubscription(url: String, name: String) {
        showLoading()
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val importResult = AngConfigManager.importBatchConfig(this@RecommendedServersActivity, url, "", true)
                val hasServer = com.v2plus.app.handler.MmkvManager.ensureValidSelectedServer()
                withContext(Dispatchers.Main) {
                    hideLoading()
                    when {
                        importResult.subscriptionCount > 0 || importResult.configCount > 0 -> {
                            val message = AngConfigManager.describeImportResult(this@RecommendedServersActivity, importResult)
                            if (message != null) {
                                toast(message)
                            } else if (!hasServer) {
                                toast(R.string.title_select_server_after_subscription)
                            }
                            finish()
                        }
                        else -> toast(getString(R.string.failed_to_add_subscription))
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    hideLoading()
                    toast(getString(R.string.failed_to_add_subscription))
                }
            }
        }
    }

    data class RecommendedServer(
        val name: String,
        val description: String,
        val telegramUrl: String,
        val subscriptionUrl: String
    )
}