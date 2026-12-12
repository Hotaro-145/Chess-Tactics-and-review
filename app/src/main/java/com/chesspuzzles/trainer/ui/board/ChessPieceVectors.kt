package com.chesspuzzles.trainer.ui.board

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.caverock.androidsvg.SVG
import com.chesspuzzles.trainer.chess.Piece
import com.chesspuzzles.trainer.chess.PieceColor
import com.chesspuzzles.trainer.chess.PieceType
import com.chesspuzzles.trainer.data.PieceSetId
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

object PieceBitmapCache {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()
    private const val RENDER_PX = 256

    fun getBitmap(context: Context, pieceSet: PieceSetId, piece: Piece): ImageBitmap? {
        val code = pieceCode(piece)
        val key = "${pieceSet.assetDir}/$code"
        cache[key]?.let { return it }

        return runCatching {
            val path = "pieces/${pieceSet.assetDir}/$code.svg"
            context.assets.open(path).use { stream ->
                val svg = SVG.getFromInputStream(stream)
                svg.setDocumentWidth(RENDER_PX.toFloat())
                svg.setDocumentHeight(RENDER_PX.toFloat())
                val bmp = Bitmap.createBitmap(RENDER_PX, RENDER_PX, Bitmap.Config.ARGB_8888)
                val canvas = AndroidCanvas(bmp)
                svg.renderToCanvas(canvas)
                val img = bmp.asImageBitmap()
                cache[key] = img
                img
            }
        }.getOrNull()
    }

    fun preloadSet(context: Context, pieceSet: PieceSetId) {
        val colors = listOf(PieceColor.WHITE, PieceColor.BLACK)
        val types = PieceType.entries
        for (c in colors) {
            for (t in types) {
                getBitmap(context, pieceSet, Piece(c, t))
            }
        }
    }

    fun preloadAllSetPreviews(context: Context) {
        val knight = Piece(PieceColor.WHITE, PieceType.KNIGHT)
        for (setId in PieceSetId.entries) {
            getBitmap(context, setId, knight)
        }
    }

    private fun pieceCode(piece: Piece): String {
        val colorChar = if (piece.color == PieceColor.WHITE) 'w' else 'b'
        val typeChar = when (piece.type) {
            PieceType.KING -> 'K'
            PieceType.QUEEN -> 'Q'
            PieceType.ROOK -> 'R'
            PieceType.BISHOP -> 'B'
            PieceType.KNIGHT -> 'N'
            PieceType.PAWN -> 'P'
        }
        return "$colorChar$typeChar"
    }
}

@Composable
fun ChessPieceIcon(
    piece: Piece,
    pieceSet: PieceSetId,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap = remember(piece, pieceSet) {
        PieceBitmapCache.getBitmap(context, pieceSet, piece)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        if (bitmap != null) {
            val side = size.minDimension.roundToInt().coerceAtLeast(1)
            val left = ((size.width - side) / 2f).roundToInt()
            val top = ((size.height - side) / 2f).roundToInt()
            drawImage(
                image = bitmap,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(side, side)
            )
        }
    }
}

fun DrawScope.drawChessPiece(
    context: Context,
    piece: Piece,
    pieceSet: PieceSetId,
    topLeft: Offset,
    squareSize: Float,
    alpha: Float = 1f
) {
    val bmp = PieceBitmapCache.getBitmap(context, pieceSet, piece) ?: return
    val pad = squareSize * 0.04f
    val drawSize = (squareSize - pad * 2f).roundToInt().coerceAtLeast(1)
    drawImage(
        image = bmp,
        dstOffset = IntOffset((topLeft.x + pad).roundToInt(), (topLeft.y + pad).roundToInt()),
        dstSize = IntSize(drawSize, drawSize),
        alpha = alpha
    )
}
