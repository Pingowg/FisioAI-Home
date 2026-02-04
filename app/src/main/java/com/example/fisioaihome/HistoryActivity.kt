package com.example.fisioaihome

import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class HistoryActivity : AppCompatActivity() {

    private lateinit var recyclerSessions: RecyclerView
    private lateinit var btnBack: Button   // ✅ BUTTON NORMAL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)

        btnBack = findViewById(R.id.btnBack)
        recyclerSessions = findViewById(R.id.recyclerSessions)

        recyclerSessions.layoutManager = LinearLayoutManager(this)

        recyclerSessions.adapter = HistoryAdapter(
            listOf(
                "Sessão 01 - 12 movimentos",
                "Sessão 02 - 18 movimentos",
                "Sessão 03 - 25 movimentos"
            )
        )

        btnBack.setOnClickListener {
            finish()
        }
    }
}
