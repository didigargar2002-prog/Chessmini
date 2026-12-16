package com.chessmini.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move

class MainActivity : Activity() {

    private val light = Color.rgb(238, 216, 181)
    private val dark = Color.rgb(181, 136, 99)
    private val selectedColor = Color.rgb(167, 139, 250)
    private val targetColor = Color.rgb(115, 145, 100)

    private var chess = Board()
    private var selected: Square? = null
    private var legalMoves = listOf<Move>()
    private var moveCount = 0
    private var boardFlipped = false

    private lateinit var boardView: GridLayout
    private lateinit var info: TextView
    private val cells = ArrayList<TextView>()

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
            setTextColor(selectedColor)
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 24)
        }
        root.addView(subtitle)

        boardView = GridLayout(this).apply {
            columnCount = 8
            rowCount = 8
        }

        val density = resources.displayMetrics.density
        val size = ((resources.displayMetrics.widthPixels -
            32 * density) / 8).toInt()

        for (i in 0 until 64) {
            val row = i / 8
            val col = i % 8
            val square = squareForCell(i)

            val cell = TextView(this).apply {
                textSize = 34f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setOnClickListener { onSquareTap(squareForCell(i)) }
            }

            cells.add(cell)
            boardView.addView(cell, GridLayout.LayoutParams().apply {
                width = size
                height = size
            })
        }

        root.addView(boardView)

        info = TextView(this).apply {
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

        val newGame = makeButton("New game")
        newGame.setOnClickListener {
            chess = Board()
            selected = null
            legalMoves = emptyList()
            moveCount = 0
            renderBoard()
        }

        val undo = makeButton("Undo")
        undo.setOnClickListener {
            if (moveCount > 0) {
                chess.undoMove()
                moveCount--
                selected = null
                legalMoves = emptyList()
                renderBoard()
            }
        }

        val rotate = makeButton("↻ Rotate")
        rotate.setOnClickListener {
            boardFlipped = !boardFlipped
            renderBoard()
        }

        buttons.addView(newGame, LinearLayout.LayoutParams(0, dp(48), 1f))
        buttons.addView(undo, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(buttons)

        val rotateRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER
        }
        rotateRow.addView(rotate, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(rotateRow)

        setContentView(root)
        renderBoard()
    }

    private fun makeButton(label: String): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(55, 48, 75))
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun squareAt(row: Int, col: Int): Square {
        val file = ('A'.code + col).toChar()
        val rank = 8 - row
        return Square.valueOf("$file$rank")
    }

    private fun squareForCell(index: Int): Square {
        val visualRow = index / 8
        val visualCol = index % 8
        val row = if (boardFlipped) 7 - visualRow else visualRow
        val col = if (boardFlipped) 7 - visualCol else visualCol
        return squareAt(row, col)
    }

    private fun onSquareTap(square: Square) {
        if (chess.isMated || chess.isStaleMate || chess.isDraw) return

        val current = selected

        if (current != null) {
            val matching = legalMoves.filter {
                it.from == current && it.to == square
            }

            if (matching.isNotEmpty()) {
                val side = chess.sideToMove

                val promotions = if (side == Side.WHITE) {
                    listOf(
                        Piece.WHITE_QUEEN,
                        Piece.WHITE_ROOK,
                        Piece.WHITE_BISHOP,
                        Piece.WHITE_KNIGHT
                    )
                } else {
                    listOf(
                        Piece.BLACK_QUEEN,
                        Piece.BLACK_ROOK,
                        Piece.BLACK_BISHOP,
                        Piece.BLACK_KNIGHT
                    )
                }

                val promotionMoves = matching.filter {
                    it.promotion in promotions
                }

                if (promotionMoves.isNotEmpty()) {
                    val labels = arrayOf(
                        "Ферзь ♕",
                        "Ладья ♖",
                        "Слон ♗",
                        "Конь ♘"
                    )

                    android.app.AlertDialog.Builder(this)
                        .setTitle("Превращение пешки")
                        .setItems(labels) { _, which ->
                            val chosen = promotionMoves.firstOrNull {
                                it.promotion == promotions[which]
                            }
                            if (chosen != null) playMove(chosen)
                        }
                        .setOnCancelListener {
                            selected = null
                            legalMoves = emptyList()
                            renderBoard()
                        }
                        .show()
                } else {
                    playMove(matching.first())
                }
                return
            }
        }

        val piece = chess.getPiece(square)
        val sideName = chess.sideToMove.name
        val pieceName = piece.name

        if (piece != Piece.NONE &&
            pieceName.startsWith(sideName)) {
            selected = square
            legalMoves = chess.legalMoves().filter {
                it.from == square
            }
        } else {
            selected = null
            legalMoves = emptyList()
        }

        renderBoard()
    }

    private fun playMove(move: Move) {
        val success = chess.doMove(move)
        if (success) {
            moveCount++
        }
        selected = null
        legalMoves = emptyList()
        renderBoard(if (success) move.to else null)
    }

    private fun pieceSymbol(piece: Piece): String {
        return when (piece.name) {
            "WHITE_KING" -> "♔"
            "WHITE_QUEEN" -> "♕"
            "WHITE_ROOK" -> "♖"
            "WHITE_BISHOP" -> "♗"
            "WHITE_KNIGHT" -> "♘"
            "WHITE_PAWN" -> "♙"
            "BLACK_KING" -> "♚"
            "BLACK_QUEEN" -> "♛"
            "BLACK_ROOK" -> "♜"
            "BLACK_BISHOP" -> "♝"
            "BLACK_KNIGHT" -> "♞"
            "BLACK_PAWN" -> "♟"
            else -> ""
        }
    }

    private fun renderBoard(animatedSquare: Square? = null) {
        for (i in 0 until 64) {
            val row = i / 8
            val col = i % 8
            val square = squareForCell(i)
            val piece = chess.getPiece(square)
            val cell = cells[i]

            cell.text = pieceSymbol(piece)

            cell.animate().cancel()
            if (square == animatedSquare && piece != Piece.NONE) {
                cell.scaleX = 0.65f
                cell.scaleY = 0.65f
                cell.alpha = 0f
                cell.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(180)
                    .start()
            } else {
                cell.scaleX = 1f
                cell.scaleY = 1f
                cell.alpha = 1f
            }
            cell.setBackgroundColor(
                if ((row + col) % 2 == 0) light else dark
            )

            if (selected == square) {
                cell.setBackgroundColor(selectedColor)
            } else if (legalMoves.any { it.to == square }) {
                cell.setBackgroundColor(targetColor)
            }

            cell.setTextColor(
                if (piece.name.startsWith("BLACK")) {
                    Color.BLACK
                } else {
                    Color.WHITE
                }
            )
        }

        info.text = when {
            chess.isMated ->
                if (chess.sideToMove == Side.WHITE)
                    "Checkmate — Black wins"
                else
                    "Checkmate — White wins"

            chess.isStaleMate -> "Draw — Stalemate"

            chess.isDraw -> "Draw"

            chess.isKingAttacked ->
                if (chess.sideToMove == Side.WHITE)
                    "White is in check"
                else
                    "Black is in check"

            chess.sideToMove == Side.WHITE -> "White to move"

            else -> "Black to move"
        }
    }
}
