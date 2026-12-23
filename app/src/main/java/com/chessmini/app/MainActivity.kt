package com.chessmini.app

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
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
    private var fullScreen = false
    private lateinit var rootLayout: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var subtitleView: TextView
    private lateinit var controlsRow: LinearLayout
    private lateinit var botRow: LinearLayout
    private lateinit var rotateRow: LinearLayout
    private lateinit var fullScreenButton: Button
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var boardView: GridLayout
    private lateinit var boardContainer: FrameLayout
    private var boardCellSize = 0
    private lateinit var info: TextView
    private val cells = ArrayList<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(12, 12, 12, 12)
            setBackgroundColor(Color.rgb(16, 17, 22))
        }

        titleView = TextView(this).apply {
            text = "ChessMini"
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        rootLayout.addView(titleView)

        subtitleView = TextView(this).apply {
            text = "CHESS • PLAY • ANALYZE"
            textSize = 11f
            setTextColor(selectedColor)
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 24)
        }
        rootLayout.addView(subtitleView)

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
                textSize = 39f
                gravity = Gravity.CENTER
                includeFontPadding = false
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
        boardContainer = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.rgb(24, 25, 30))
                setStroke(dp(3), Color.rgb(225, 190, 130))
                cornerRadius = dp(5).toFloat()
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            clipToPadding = true
        }
        boardContainer.addView(
            boardView,
            FrameLayout.LayoutParams(size * 8, size * 8)
        )
        rootLayout.addView(
            boardContainer,
            LinearLayout.LayoutParams(size * 8, size * 8)
        )

        info = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 16)
        }
        rootLayout.addView(info)

        controlsRow = LinearLayout(this).apply {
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

        controlsRow.addView(newGame, LinearLayout.LayoutParams(0, dp(48), 1f))
        controlsRow.addView(undo, LinearLayout.LayoutParams(0, dp(48), 1f))
        rootLayout.addView(controlsRow)

        botRow = LinearLayout(this).apply { gravity = Gravity.CENTER }
        botRow.addView(bot, LinearLayout.LayoutParams(-1, dp(48)))
        rootLayout.addView(botRow)

        rotateRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER
        }
        rotateRow.addView(rotate, LinearLayout.LayoutParams(0, dp(48), 1f))
        fullScreenButton = makeButton("⛶ На весь экран")
        fullScreenButton.setOnClickListener { toggleFullScreen() }
        rotateRow.addView(fullScreenButton, LinearLayout.LayoutParams(0, dp(48), 1f))
        rootLayout.addView(rotateRow)

        setContentView(rootLayout)
        renderBoard()
        rootLayout.post { resizeBoardForScreen() }
    }

    override fun onBackPressed() {
        if (fullScreen) {
            toggleFullScreen()
        } else {
            super.onBackPressed()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::rootLayout.isInitialized) {
            rootLayout.post { resizeBoardForScreen() }
        }
    }

    @Suppress("DEPRECATION")
    private fun toggleFullScreen() {
        fullScreen = !fullScreen
        if (fullScreen) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
            titleView.visibility = View.GONE
            subtitleView.visibility = View.GONE
            info.visibility = View.GONE
            controlsRow.visibility = View.GONE
            botRow.visibility = View.GONE
            rotateRow.visibility = View.GONE
            rootLayout.setPadding(0, 0, 0, 0)
            fullScreenButton.text = "⤢"
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            titleView.visibility = View.VISIBLE
            subtitleView.visibility = View.VISIBLE
            info.visibility = View.VISIBLE
            controlsRow.visibility = View.VISIBLE
            botRow.visibility = View.VISIBLE
            rotateRow.visibility = View.VISIBLE
            rootLayout.setPadding( dp(12), dp(12), dp(12), dp(12))
            fullScreenButton.text = "⛶ На весь экран"
        }
        rootLayout.post { resizeBoardForScreen() }
    }

    private fun resizeBoardForScreen() {
        if (!::boardView.isInitialized || !::boardContainer.isInitialized) return
        val availableWidth = rootLayout.width - rootLayout.paddingLeft - rootLayout.paddingRight
        val availableHeight = rootLayout.height - rootLayout.paddingTop - rootLayout.paddingBottom
        val boardSize = if (fullScreen) {
            minOf(availableWidth, availableHeight)
        } else {
            minOf(availableWidth, dp(430))
        }.coerceAtLeast(dp(240))
        val innerSize = boardSize - dp(6)
        boardCellSize = innerSize / 8
        val actualSize = boardCellSize * 8 + dp(6)
        val cellSize = boardCellSize
        for (i in 0 until 64) {
            val params = boardView.getChildAt(i).layoutParams as GridLayout.LayoutParams
            params.width = cellSize
            params.height = cellSize
            boardView.getChildAt(i).layoutParams = params
            (boardView.getChildAt(i) as TextView).textSize = (cellSize / resources.displayMetrics.density * 0.72f).coerceIn(22f, 54f)
        }
        boardView.layoutParams = FrameLayout.LayoutParams(cellSize * 8, cellSize * 8, Gravity.CENTER)
        boardContainer.layoutParams = LinearLayout.LayoutParams(actualSize, actualSize).apply {
            gravity = Gravity.CENTER
        }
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
