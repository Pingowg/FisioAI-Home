package com.example.fisioaihome

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.fisioaihome.data.AppDatabase
import com.example.fisioaihome.data.SessionAdapter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var btnClear: Button
    private lateinit var adapter: SessionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        recyclerView = findViewById(R.id.recyclerHistory)
        btnClear = findViewById(R.id.btnClearHistory)

        adapter = SessionAdapter()

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        carregarHistorico()

        btnClear.setOnClickListener {
            limparHistorico()
        }
    }

    private fun carregarHistorico() {
        CoroutineScope(Dispatchers.IO).launch {
            val sessions =
                AppDatabase.getDatabase(this@HistoryActivity)
                    .sessionDao()
                    .getAllSessions()

            withContext(Dispatchers.Main) {
                adapter.submitList(sessions)
            }
        }
    }

    private fun limparHistorico() {
        CoroutineScope(Dispatchers.IO).launch {
            AppDatabase.getDatabase(this@HistoryActivity)
                .sessionDao()
                .deleteAll()

            withContext(Dispatchers.Main) {
                adapter.submitList(emptyList())
            }
        }
    }
}
