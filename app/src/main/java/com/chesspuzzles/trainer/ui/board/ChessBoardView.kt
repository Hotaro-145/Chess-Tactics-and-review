package com.chesspuzzles.trainer.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesspuzzles.trainer.chess.BoardState
import com.chesspuzzles.trainer.chess.ChessEngine
import com.chesspuzzles.trainer.chess.Move
import com.chesspuzzles.trainer.chess.Piece
import com.chesspuzzles.trainer.chess.PieceColor
import com.chesspuzzles.trainer.chess.PieceType
import com.chesspuzzles.trainer.chess.Square
import com.chesspuzzles.trainer.data.BoardAnimationSpeed
import com.chesspuzzles.trainer.data.BoardThemeId
import com.chesspuzzles.trainer.data.PieceSetId
import com.chesspuzzles.trainer.ui.theme.BoardPalettes
import com.chesspuzzles.trainer.ui.theme.ErrorRed
import kotlin.math.hypot

@Composable
fun ChessBoardView(
    boardState: BoardState,
    whiteAtBottom: Boolean,
    boardThemeId: BoardThemeId,
    pieceSetId: PieceSetId,
    animationSpeed: BoardAnimationSpeed,
    showCoordinates: Boolean,
    interactive: Boolean,
    lastMove: Move?,
    hintFrom: Square?,
    hintTo: Square?,
    wrongMove: Move?,
    onMoveAttempt: (Move) -> Unit,
    modifier: Modifier = Modifier,
    bestMoveArrow: Move? = null
) {
    val context = LocalContext.current
    val palette = BoardPalettes.get(boardThemeId)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop

    LaunchedEffect(pieceSetId) {
        PieceBitmapCache.preloadSet(context, pieceSetId)
    }

    var selectedSquare by remember { mutableStateOf<Square?>(null) }
    var draggedFrom by remember { mutableStateOf<Square?>(null) }
    var dragPointer by remember { mutableStateOf<Offset?>(null) }
    var hoveredSquare by remember { mutableStateOf<Square?>(null) }
    var skipNextAnimation by remember { mutableStateOf(false) }
    var pendingPromotion by remember { mutableStateOf<Pair<Square, Square>?>(null) }

    // Clear selection when board changes
    LaunchedEffect(boardState) {
        selectedSquare = null
        draggedFrom = null
        dragPointer = null
        hoveredSquare = null
        pendingPromotion = null
    }

    val legalMovesForActive = remember(boardState, selectedSquare, draggedFrom) {
        val src = draggedFrom ?: selectedSquare
        if (src != null && interactive) {
            ChessEngine.legalMovesFrom(boardState, src)
        } else {
            emptyList()
        }
    }

    val legalDestinations = remember(legalMovesForActive) {
        legalMovesForActive.map { it.to }.distinct()
    }

    val checkKingSquare = remember(boardState) {
        if (ChessEngine.isInCheck(boardState, boardState.sideToMove)) {
            boardState.findKing(boardState.sideToMove)
        } else {
            null
        }
    }

    // Smooth piece sliding animation for lastMove (starts at 0f on first frame to avoid destination flash/jitter)
    val shouldAnimateMove = lastMove != null && animationSpeed != BoardAnimationSpeed.OFF && !skipNextAnimation
    val animProgress = remember(lastMove, boardState) {
        Animatable(if (shouldAnimateMove) 0f else 1f)
    }
    LaunchedEffect(animProgress) {
        if (skipNextAnimation) {
            skipNextAnimation = false
        }
        if (animProgress.value < 1f) {
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = animationSpeed.durationMs,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    // Wrong move flash animation
    val wrongFlash = remember { Animatable(0f) }
    LaunchedEffect(wrongMove) {
        if (wrongMove != null) {
            wrongFlash.snapTo(1f)
            wrongFlash.animateTo(0f, tween(durationMillis = 420))
        } else {
            wrongFlash.snapTo(0f)
        }
    }

    fun trySubmitMove(from: Square, to: Square, viaDrag: Boolean) {
        val candidates = ChessEngine.legalMovesFrom(boardState, from).filter { it.to == to }
        if (candidates.isEmpty()) return
        if (candidates.any { it.promotion != null }) {
            pendingPromotion = from to to
        } else {
            if (viaDrag) skipNextAnimation = true
            selectedSquare = null
            onMoveAttempt(candidates.first())
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    ) {
        val boardPx = with(density) { maxWidth.toPx() }
        val sqPx = boardPx / 8f

        fun squareToTopLeft(sq: Square): Offset {
            val col = if (whiteAtBottom) sq.file else 7 - sq.file
            val row = if (whiteAtBottom) 7 - sq.rank else sq.rank
            return Offset(col * sqPx, row * sqPx)
        }

        fun offsetToSquare(pos: Offset): Square? {
            if (pos.x < 0f || pos.y < 0f || pos.x >= boardPx || pos.y >= boardPx) return null
            val col = (pos.x / sqPx).toInt().coerceIn(0, 7)
            val row = (pos.y / sqPx).toInt().coerceIn(0, 7)
            val file = if (whiteAtBottom) col else 7 - col
            val rank = if (whiteAtBottom) 7 - row else row
            return Square.of(file, rank)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(boardState, whiteAtBottom, interactive) {
                    if (!interactive) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPos = down.position
                        val downSq = offsetToSquare(downPos) ?: return@awaitEachGesture

                        val currentSelected = selectedSquare
                        val canCompleteTap = currentSelected != null &&
                            ChessEngine.legalMovesFrom(boardState, currentSelected).any { it.to == downSq }

                        if (canCompleteTap) {
                            down.consume()
                            trySubmitMove(currentSelected!!, downSq, viaDrag = false)
                            return@awaitEachGesture
                        }

                        val piece = boardState.pieceAt(downSq)
                        if (piece == null || piece.color != boardState.sideToMove) {
                            selectedSquare = null
                            return@awaitEachGesture
                        }

                        down.consume()
                        var isDragging = false
                        selectedSquare = downSq

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (isDragging) {
                                    val dropSq = offsetToSquare(change.position)
                                    if (dropSq != null && dropSq != downSq) {
                                        trySubmitMove(downSq, dropSq, viaDrag = true)
                                    }
                                    draggedFrom = null
                                    dragPointer = null
                                    hoveredSquare = null
                                }
                                break
                            }

                            val dist = hypot(change.position.x - downPos.x, change.position.y - downPos.y)
                            if (!isDragging && dist > touchSlop) {
                                isDragging = true
                                draggedFrom = downSq
                            }
                            if (isDragging) {
                                change.consume()
                                dragPointer = change.position
                                hoveredSquare = offsetToSquare(change.position)
                            }
                        }
                    }
                }
        ) {
            // 1. Draw squares & highlights
            for (row in 0 until 8) {
                for (col in 0 until 8) {
                    val file = if (whiteAtBottom) col else 7 - col
                    val rank = if (whiteAtBottom) 7 - row else row
                    val sq = Square.of(file, rank)
                    val isLight = (file + rank) % 2 != 0

                    val baseColor = when {
                        selectedSquare == sq || draggedFrom == sq -> palette.selectedSquare
                        lastMove?.from == sq || lastMove?.to == sq ->
                            if (isLight) palette.lastMoveLight else palette.lastMoveDark
                        else -> if (isLight) palette.lightSquare else palette.darkSquare
                    }

                    val topLeft = Offset(col * sqPx, row * sqPx)
                    drawRect(
                        color = baseColor,
                        topLeft = topLeft,
                        size = Size(sqPx + 0.5f, sqPx + 0.5f)
                    )

                    if (hintFrom == sq) {
                        drawRect(color = palette.hintSource, topLeft = topLeft, size = Size(sqPx, sqPx))
                    }
                    if (hintTo == sq) {
                        drawRect(color = palette.hintTarget, topLeft = topLeft, size = Size(sqPx, sqPx))
                    }
                    if (hoveredSquare == sq && draggedFrom != null) {
                        drawRect(
                            color = Color.White.copy(alpha = 0.25f),
                            topLeft = topLeft,
                            size = Size(sqPx, sqPx),
                            style = Stroke(width = sqPx * 0.08f)
                        )
                    }
                    if (wrongMove != null && (wrongMove.from == sq || wrongMove.to == sq) && wrongFlash.value > 0f) {
                        drawRect(
                            color = ErrorRed.copy(alpha = 0.55f * wrongFlash.value),
                            topLeft = topLeft,
                            size = Size(sqPx, sqPx)
                        )
                    }

                    // King in check radial glow
                    if (checkKingSquare == sq) {
                        val center = Offset(topLeft.x + sqPx / 2f, topLeft.y + sqPx / 2f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xD9E53935), Color(0x00E53935)),
                                center = center,
                                radius = sqPx * 0.62f
                            ),
                            radius = sqPx * 0.62f,
                            center = center
                        )
                    }

                    // Coordinates
                    if (showCoordinates) {
                        val coordColor = if (isLight) palette.coordinateOnLight else palette.coordinateOnDark
                        val coordStyle = TextStyle(
                            color = coordColor,
                            fontSize = (sqPx * 0.21f / density.density).sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (col == 0) {
                            val label = ('1' + rank).toString()
                            drawText(
                                textMeasurer = textMeasurer,
                                text = label,
                                topLeft = Offset(topLeft.x + sqPx * 0.07f, topLeft.y + sqPx * 0.04f),
                                style = coordStyle
                            )
                        }
                        if (row == 7) {
                            val label = ('a' + file).toString()
                            val layout = textMeasurer.measure(label, style = coordStyle)
                            drawText(
                                textLayoutResult = layout,
                                topLeft = Offset(
                                    topLeft.x + sqPx - layout.size.width - sqPx * 0.07f,
                                    topLeft.y + sqPx - layout.size.height - sqPx * 0.03f
                                )
                            )
                        }
                    }
                }
            }

            // 2. Legal move indicators
            for (dest in legalDestinations) {
                val tl = squareToTopLeft(dest)
                val center = Offset(tl.x + sqPx / 2f, tl.y + sqPx / 2f)
                val isOccupied = boardState.pieceAt(dest) != null
                if (isOccupied) {
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.22f),
                        radius = sqPx * 0.43f,
                        center = center,
                        style = Stroke(width = sqPx * 0.09f)
                    )
                } else {
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.22f),
                        radius = sqPx * 0.16f,
                        center = center
                    )
                }
            }

            // 3. Draw static pieces (skip currently dragged or currently animating piece)
            val isAnimatingMove = lastMove != null && animProgress.value < 1f
            for (idx in 0 until 64) {
                val sq = Square(idx)
                val piece = boardState.squares[idx] ?: continue
                if (draggedFrom == sq) continue
                if (isAnimatingMove && lastMove?.to == sq) continue

                drawChessPiece(
                    context = context,
                    piece = piece,
                    pieceSet = pieceSetId,
                    topLeft = squareToTopLeft(sq),
                    squareSize = sqPx
                )
            }

            // 4. Draw sliding animated piece
            val animatedMove = lastMove
            if (isAnimatingMove) {
                val movedPiece = boardState.pieceAt(animatedMove!!.to)
                if (movedPiece != null) {
                    val fromPos = squareToTopLeft(animatedMove.from)
                    val toPos = squareToTopLeft(animatedMove.to)
                    val t = animProgress.value
                    val curPos = Offset(
                        x = fromPos.x + (toPos.x - fromPos.x) * t,
                        y = fromPos.y + (toPos.y - fromPos.y) * t
                    )
                    drawChessPiece(
                        context = context,
                        piece = movedPiece,
                        pieceSet = pieceSetId,
                        topLeft = curPos,
                        squareSize = sqPx
                    )
                }
            }

            // 5. Draw dragged piece floating under finger
            val draggingSq = draggedFrom
            val pointer = dragPointer
            if (draggingSq != null && pointer != null) {
                val dragPiece = boardState.pieceAt(draggingSq)
                if (dragPiece != null) {
                    val dragSize = sqPx * 1.18f
                    drawChessPiece(
                        context = context,
                        piece = dragPiece,
                        pieceSet = pieceSetId,
                        topLeft = Offset(pointer.x - dragSize / 2f, pointer.y - dragSize * 0.7f),
                        squareSize = dragSize
                    )
                }
            }

            // 6. Draw best-move arrow overlay (Game Review)
            if (bestMoveArrow != null) {
                val fromTl = squareToTopLeft(bestMoveArrow.from)
                val toTl = squareToTopLeft(bestMoveArrow.to)
                val start = Offset(fromTl.x + sqPx * 0.5f, fromTl.y + sqPx * 0.5f)
                val end = Offset(toTl.x + sqPx * 0.5f, toTl.y + sqPx * 0.5f)
                val dx = end.x - start.x
                val dy = end.y - start.y
                val len = kotlin.math.hypot(dx, dy)
                if (len > 1f) {
                    val ux = dx / len
                    val uy = dy / len
                    val px = -uy
                    val py = ux
                    val arrowColor = Color(0xCC2E8B57)
                    val headLen = sqPx * 0.36f
                    val headWidth = sqPx * 0.25f
                    val shaftEnd = Offset(end.x - ux * (headLen * 0.72f), end.y - uy * (headLen * 0.72f))
                    val shaftStart = Offset(start.x + ux * (sqPx * 0.16f), start.y + uy * (sqPx * 0.16f))

                    drawLine(
                        color = arrowColor,
                        start = shaftStart,
                        end = shaftEnd,
                        strokeWidth = sqPx * 0.16f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round
                    )
                    val headPath = androidx.compose.ui.graphics.Path().apply {
                        moveTo(end.x, end.y)
                        lineTo(
                            end.x - ux * headLen + px * headWidth,
                            end.y - uy * headLen + py * headWidth
                        )
                        lineTo(
                            end.x - ux * headLen - px * headWidth,
                            end.y - uy * headLen - py * headWidth
                        )
                        close()
                    }
                    drawPath(headPath, color = arrowColor)
                }
            }
        }

        // Promotion chooser overlay
        val promo = pendingPromotion
        if (promo != null) {
            val (from, to) = promo
            val promoColor = boardState.sideToMove
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { pendingPromotion = null },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 6.dp,
                    shadowElevation = 12.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            listOf(
                                PieceType.QUEEN,
                                PieceType.ROOK,
                                PieceType.BISHOP,
                                PieceType.KNIGHT
                            ).forEach { type ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clickable {
                                            pendingPromotion = null
                                            selectedSquare = null
                                            onMoveAttempt(Move(from, to, type))
                                        }
                                ) {
                                    Box(modifier = Modifier.padding(8.dp)) {
                                        ChessPieceIcon(
                                            piece = Piece(promoColor, type),
                                            pieceSet = pieceSetId
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
