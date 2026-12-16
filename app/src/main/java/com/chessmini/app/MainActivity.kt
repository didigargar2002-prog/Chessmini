package com.chessmini.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {

    private val light = Color.rgb(238, 216, 181)
    private val dark = Color.rgb(181, 136, 99)
    private val pieces = arrayOf(
        "♜","♞","♝","♛","♚","♝","♞","♜",
        "♟","♟","♟","♟","♟","♟","♟","♟",
        "","","","","","","","",
        "","","","","","","","",
        "","","","","","","","",
        "","","","","","","","",
        "♙","♙","♙","♙","♙","♙","♙","♙",
        "♖","♘","♗","♕","♔","♗","♘","♖"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(16, 24, 16, 16)
            setBackgroundColor(Color.rgb(16, 17, 22))
        }

        val title = TextView(this).apply {
            text = "ChessMini"
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "CHESS • PLAY • ANALYZE"
            textSize = 11f
            setTextColor(Color.rgb(167, 139, 250))
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 24)
        }
        root.addView(subtitle)

        val board = GridLayout(this).apply {
            columnCount = 8
            rowCount = 8
        }

        val size = (resources.displayMetrics.widthPixels -
            (32 * resources.displayMetrics.density).toInt()) / 8

        for (i in 0 until 64) {
            val row = i / 8
            val col = i % 8

            val square = TextView(this).apply {
                text = pieces[i]
                textSize = 34f
                gravity = Gravity.CENTER
                setTextColor(if (row < 2) Color.BLACK else Color.WHITE)
                setBackgroundColor(if ((row + col) % 2 == 0) light else dark)
            }

            board.addView(square, GridLayout.LayoutParams().apply {
                width = size
                height = size
            })
        }

        root.addView(board)

        val info = TextView(this).apply {
            text = "White to move"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 16)
        }
        root.addView(info)

        val buttons = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }

        listOf("New game", "Undo", "Analyze").forEach { label ->
            val button = Button(this).apply {
                text = label
                isAllCaps = false
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.rgb(55, 48, 75))
            }
            buttons.addView(button, LinearLayout.LayoutParams(
                0, -48, 1f
            ).apply {
                setMargins(4, 0, 4, 0)
            })
        }

        root.addView(buttons)
        setContentView(root)
    }
}
