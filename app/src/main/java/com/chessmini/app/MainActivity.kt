package com.chessmini.app

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.*
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move
import kotlin.random.Random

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
    private var botEnabled = false
    private var botThinking = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var boardView: GridLayout
    private lateinit var boardContainer: FrameLayout
    private var boardCellSize = 0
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

        boardCellSize = size
        boardContainer = FrameLayout(this)
        boardContainer.addView(
            boardView,
            FrameLayout.LayoutParams(size * 8, size * 8)
        )
        root.addView(
            boardContainer,
            LinearLayout.LayoutParams(size * 8, size * 8)
        )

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
            mainHandler.removeCallbacksAndMessages(null)
            botThinking = false
            chess = Board()
            selected = null
            legalMoves = emptyList()
            moveCount = 0
            renderBoard()
        }

        val undo = makeButton("Undo")
        undo.setOnClickListener {
            mainHandler.removeCallbacksAndMessages(null)
            botThinking = false
            if (moveCount > 0) {
                chess.undoMove()
                moveCount--
                if (botEnabled && chess.sideToMove == Side.BLACK && moveCount > 0) {
                    chess.undoMove()
                    moveCount--
                }
                selected = null
                legalMoves = emptyList()
                renderBoard()
            }
        }

        val bot = makeButton("Бот: выкл.")
        bot.setOnClickListener {
            mainHandler.removeCallbacksAndMessages(null)
            botEnabled = !botEnabled
            botThinking = false
            chess = Board()
            selected = null
            legalMoves = emptyList()
            moveCount = 0
            bot.text = if (botEnabled) "Бот: 500 Elo" else "Бот: выкл."
            renderBoard()
        }

        val rotate = makeButton("↻ Rotate")
        rotate.setOnClickListener {
            boardFlipped = !boardFlipped
            renderBoard()
        }

        buttons.addView(newGame, LinearLayout.LayoutParams(0, dp(48), 1f))
        buttons.addView(undo, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(buttons)

        val botRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        botRow.addView(bot, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(botRow)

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
        if (botEnabled && (chess.sideToMove != Side.WHITE || botThinking)) return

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
        val movingPiece = chess.getPiece(move.from)
        val capturedSquare = when {
            chess.getPiece(move.to) != Piece.NONE -> move.to
            movingPiece.name.endsWith("_PAWN") &&
                move.from.toString()[0] != move.to.toString()[0] ->
                Square.valueOf(
                    "${move.to.toString()[0]}${move.from.toString()[1]}"
                )
            else -> null
        }
        val capturedPiece = capturedSquare?.let { chess.getPiece(it) }

        val success = chess.doMove(move)
        if (success) moveCount++

        selected = null
        legalMoves = emptyList()
        renderBoard()

        if (success) {
            val movedPiece = chess.getPiece(move.to)
            animateMove(
                move,
                if (move.promotion != null) movingPiece else movedPiece
            )

            if (capturedSquare != null && capturedPiece != null &&
                capturedPiece != Piece.NONE
            ) {
                animateCapture(capturedSquare, capturedPiece)
            }

            if (botEnabled && chess.sideToMove == Side.BLACK &&
                !chess.isMated && !chess.isStaleMate && !chess.isDraw
            ) {
                botThinking = true
                info.text = "Бот думает…"
                mainHandler.postDelayed({
                    if (botEnabled && chess.sideToMove == Side.BLACK &&
                        !chess.isMated && !chess.isStaleMate && !chess.isDraw
                    ) {
                        val reply = chooseBotMove()
                        botThinking = false
                        if (reply != null) playMove(reply) else renderBoard()
                    } else {
                        botThinking = false
                        renderBoard()
                    }
                }, 550L)
            }
        }
    }

    private fun chooseBotMove(): Move? {
        val moves = chess.legalMoves()
        if (moves.isEmpty()) return null

        // Two-ply minimax: choose a move while accounting for the opponent's
        // strongest immediate reply. Small noise keeps the beginner bot imperfect.
        var bestMove: Move? = null
        var bestScore = Double.NEGATIVE_INFINITY

        for (move in moves) {
            if (!chess.doMove(move)) continue

            var score = evaluatePositionForBlack()

            if (!chess.isMated && !chess.isStaleMate && !chess.isDraw) {
                val replies = chess.legalMoves()
                var worstReply = Double.POSITIVE_INFINITY

                for (reply in replies) {
                    if (!chess.doMove(reply)) continue
                    val replyScore = evaluatePositionForBlack()
                    if (replyScore < worstReply) worstReply = replyScore
                    chess.undoMove()

                    // A forced mate is already the worst possible reply.
                    if (worstReply <= -10000.0) break
                }

                if (worstReply.isFinite()) score = worstReply
            }

            chess.undoMove()

            // Tiny randomness prevents identical play without overwhelming evaluation.
            score += Random.nextDouble(0.0, 0.18)
            if (score > bestScore) {
                bestScore = score
                bestMove = move
            }
        }

        return bestMove
    }

    private fun evaluatePositionForBlack(): Double {
        if (chess.isMated) {
            return if (chess.sideToMove == Side.WHITE) 10000.0 else -10000.0
        }
        if (chess.isDraw || chess.isStaleMate) return 0.0

        fun pieceValue(piece: Piece): Double = when {
            piece.name.endsWith("_QUEEN") -> 9.0
            piece.name.endsWith("_ROOK") -> 5.0
            piece.name.endsWith("_BISHOP") || piece.name.endsWith("_KNIGHT") -> 3.1
            piece.name.endsWith("_PAWN") -> 1.0
            else -> 0.0
        }

        var score = 0.0
        for (square in Square.values()) {
            val piece = chess.getPiece(square)
            if (piece == Piece.NONE) continue
            val value = pieceValue(piece)
            score += if (piece.name.startsWith("BLACK")) value else -value

            // A small centre bonus encourages sensible development and control.
            val squareName = square.toString()
            val fileDistance = kotlin.math.abs((squareName[0] - 'A').toDouble() - 3.5)
            val rankDistance = kotlin.math.abs((squareName[1] - '1').toDouble() - 3.5)
            val centreBonus = (3.5 - (fileDistance + rankDistance) / 2.0) * 0.035
            if (piece.name.endsWith("_KNIGHT") || piece.name.endsWith("_BISHOP") ||
                piece.name.endsWith("_PAWN")
            ) {
                score += if (piece.name.startsWith("BLACK")) centreBonus else -centreBonus
            }
        }

        if (chess.isKingAttacked) {
            score += if (chess.sideToMove == Side.WHITE) 0.35 else -0.35
        }
        return score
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

    private fun cellIndexFor(square: Square): Int {
        for (i in 0 until 64) {
            if (squareForCell(i) == square) return i
        }
        return -1
    }

    private fun animatePiece(
        from: Square,
        to: Square,
        piece: Piece,
        duration: Long = 240L
    ) {
        val fromIndex = cellIndexFor(from)
        val toIndex = cellIndexFor(to)
        if (fromIndex < 0 || toIndex < 0 || piece == Piece.NONE) return

        boardContainer.post {
            val source = cells[fromIndex]
            val destination = cells[toIndex]

            val moving = TextView(this).apply {
                text = pieceSymbol(piece)
                textSize = 34f
                gravity = Gravity.CENTER
                setTextColor(
                    if (piece.name.startsWith("BLACK")) Color.BLACK
                    else Color.WHITE
                )
            }

            boardContainer.addView(
                moving,
                FrameLayout.LayoutParams(boardCellSize, boardCellSize)
            )

            moving.x = source.x
            moving.y = source.y
            source.alpha = 1f
            destination.alpha = 0f

            moving.animate()
                .x(destination.x)
                .y(destination.y)
                .setDuration(duration)
                .withEndAction {
                    boardContainer.removeView(moving)
                    destination.alpha = 1f
                }
                .start()
        }
    }

    private fun animateCapture(square: Square, piece: Piece) {
        val index = cellIndexFor(square)
        if (index < 0) return

        boardContainer.post {
            val cell = cells[index]
            val fading = TextView(this).apply {
                text = pieceSymbol(piece)
                textSize = 34f
                gravity = Gravity.CENTER
                setTextColor(
                    if (piece.name.startsWith("BLACK")) Color.BLACK
                    else Color.WHITE
                )
            }

            boardContainer.addView(
                fading,
                FrameLayout.LayoutParams(boardCellSize, boardCellSize)
            )
            fading.x = cell.x
            fading.y = cell.y

            fading.animate()
                .alpha(0f)
                .scaleX(0.65f)
                .scaleY(0.65f)
                .setDuration(220)
                .withEndAction {
                    boardContainer.removeView(fading)
                }
                .start()
        }
    }

    private fun animateMove(move: Move, movedPiece: Piece) {
        animatePiece(move.from, move.to, movedPiece)

        val from = move.from.toString()
        val to = move.to.toString()

        if (movedPiece.name.endsWith("_KING") &&
            from.length == 2 && to.length == 2 &&
            from[1] == to[1] &&
            kotlin.math.abs(from[0] - to[0]) == 2
        ) {
            val rank = from[1]
            val rookFrom = if (to[0] > from[0]) "H$rank" else "A$rank"
            val rookTo = if (to[0] > from[0]) "F$rank" else "D$rank"
            val rook = if (movedPiece.name.startsWith("WHITE")) {
                Piece.WHITE_ROOK
            } else {
                Piece.BLACK_ROOK
            }

            animatePiece(
                Square.valueOf(rookFrom),
                Square.valueOf(rookTo),
                rook
            )
        }
    }

    private fun renderBoard() {
        for (i in 0 until 64) {
            val row = i / 8
            val col = i % 8
            val square = squareForCell(i)
            val piece = chess.getPiece(square)
            val cell = cells[i]

            cell.text = pieceSymbol(piece)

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
