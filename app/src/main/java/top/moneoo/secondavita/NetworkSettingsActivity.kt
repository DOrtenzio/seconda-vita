package top.moneoo.secondavita

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import top.moneoo.secondavita.databinding.ActivityNetworkSettingsBinding

class NetworkSettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNetworkSettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNetworkSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.backButton.setOnClickListener { finish() }
        binding.wifiButton.setOnClickListener { openSystemSettings(Settings.ACTION_WIFI_SETTINGS) }
        binding.mobileDataButton.setOnClickListener {
            openSystemSettings(Settings.ACTION_DATA_USAGE_SETTINGS)
        }
        binding.kioskToggleButton.setOnClickListener {
            val blocked = !KioskMode.isStatusBarBlocked(this)
            if (KioskMode.setStatusBarBlocked(this, blocked)) renderKioskState()
        }

        renderKioskState()
    }

    private fun renderKioskState() {
        val managed = KioskMode.isDeviceOwner(this)
        binding.kioskStatus.text = getString(
            if (managed && KioskMode.isStatusBarBlocked(this)) {
                R.string.network_kiosk_active
            } else if (managed) {
                R.string.network_kiosk_allowed
            } else {
                R.string.network_kiosk_unavailable
            }
        )
        binding.kioskToggleButton.visibility = if (managed) View.VISIBLE else View.GONE
        if (managed) {
            binding.kioskToggleButton.text = getString(
                if (KioskMode.isStatusBarBlocked(this)) {
                    R.string.network_kiosk_allow
                } else {
                    R.string.network_kiosk_block
                }
            )
        }
    }

    private fun openSystemSettings(action: String) {
        KioskMode.temporarilyAllowStatusBar(this)
        try {
            startActivity(Intent(action))
        } catch (_: ActivityNotFoundException) {
            KioskMode.applyStatusBarPolicy(this)
            Toast.makeText(this, R.string.network_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
}
