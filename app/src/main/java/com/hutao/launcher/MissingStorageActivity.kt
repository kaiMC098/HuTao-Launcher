package com.hutao.launcher

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity

class MissingStorageActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.storage_test_no_sdcard)
        findViewById<View?>(R.id.storage_retry_button)?.setOnClickListener {
            startActivity(Intent(this, TestStorageActivity::class.java))
            finish()
        }
    }
}
