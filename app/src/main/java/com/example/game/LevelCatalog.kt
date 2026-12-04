package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AmberPrism
import com.example.ui.theme.CoralVibrant
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletNeon
import kotlin.random.Random

enum class BrickStyle(
  val primaryColor: Color,
  val highlightColor: Color,
  val scoreValue: Long,
  val indestructible: Boolean = false,
) {
  CYAN(CyanElectric, Color(0xFFBAE6FD), 50L),
  EMERALD(EmeraldGlow, Color(0xFFA7F3D0), 60L),
  AMBER(AmberPrism, Color(0xFFFDE68A), 75L),
  CORAL(CoralVibrant, Color(0xFFFECDD3), 90L),
  VIOLET(VioletNeon, Color(0xFFDDD6FE), 120L),
  TITANIUM(IndigoSoft, Color(0xFFE0E7FF), 150L),
  STEEL(TextSecondary, Color(0xFFCBD5E1), 0L, indestructible = true),
}

data class Brick(
  val id: Int,
  val x: Float,
  val y: Float,
  val width: Float,
  val height: Float,
  val hp: Int,
  val maxHp: Int,
  val style: BrickStyle,
  val hitFlash: Float = 0f,
)

data class CampaignLevelDef(
  val number: Int,
  val name: String,
  val subtitle: String,
  val ballSpeed: Float,
  val rows: List<String>,
)

object LevelCatalog {
  const val TOTAL_CAMPAIGN_LEVELS = 6

  // Legend:
  // '.' = empty, 'C' = Cyan (1hp), 'E' = Emerald (1hp), 'A' = Amber (1hp),
  // 'R' = Coral (1hp), 'V' = Violet (2hp), 'T' = Titanium (3hp), 'S' = Steel (indestructible)
  val campaignLevels: List<CampaignLevelDef> =
    listOf(
      CampaignLevelDef(
        number = 1,
        name = "Neon Gate",
        subtitle = "Clean prism rows to warm up your aim",
        ballSpeed = 76f,
        rows =
          listOf(
            "RRRRRRRR",
            "AAAAAAAA",
            "EEEEEEEE",
            "CCCCCCCC",
          ),
      ),
      CampaignLevelDef(
        number = 2,
        name = "Prism Diamond",
        subtitle = "Armored violet core inside a crystal diamond",
        ballSpeed = 81f,
        rows =
          listOf(
            "...AA...",
            "..AVVA..",
            ".CEVVEC.",
            "CCRVVRCC",
            ".CEVVEC.",
            "..CAAC..",
          ),
      ),
      CampaignLevelDef(
        number = 3,
        name = "Twin Citadels",
        subtitle = "Break through the center lane to flank",
        ballSpeed = 85f,
        rows =
          listOf(
            "TTT..TTT",
            "RAR..RAR",
            "ECE..ECE",
            "VVV..VVV",
            "CSS..SSC",
          ),
      ),
      CampaignLevelDef(
        number = 4,
        name = "Solar Core",
        subtitle = "Crack the titanium vault at the heart",
        ballSpeed = 89f,
        rows =
          listOf(
            ".AAAAAA.",
            "ARVVVVRA",
            "AVTTTTVA",
            "ARVVVVRA",
            ".CCCCCC.",
            "..EEEE..",
          ),
      ),
      CampaignLevelDef(
        number = 5,
        name = "Cyber Lattice",
        subtitle = "Alternating armor shields and neon nodes",
        ballSpeed = 93f,
        rows =
          listOf(
            "T.V.V.T.",
            ".R.A.R.A",
            "C.E.C.E.",
            ".T.V.T.V",
            "A.R.A.R.",
            ".C.E.C.E",
          ),
      ),
      CampaignLevelDef(
        number = 6,
        name = "Apex Fortress",
        subtitle = "Master stage with steel deflectors & triple armor",
        ballSpeed = 97f,
        rows =
          listOf(
            "TTTTTTTT",
            "RVVVVVVR",
            "AECCCCEA",
            "TT.AA.TT",
            "CC.EE.CC",
            ".S....S.",
          ),
      ),
    )

  fun getCampaignLevel(levelNumber: Int): CampaignLevelDef =
    campaignLevels.firstOrNull { it.number == levelNumber } ?: campaignLevels.first()

  fun buildBricksForCampaign(levelNumber: Int): List<Brick> {
    val def = getCampaignLevel(levelNumber)
    return parseRows(def.rows)
  }

  fun buildBricksForEndlessWave(wave: Int): List<Brick> {
    val rng = Random(wave * 7919 + 42)
    val rowCount = (5 + (wave / 3)).coerceAtMost(7)
    val palette = listOf('C', 'E', 'A', 'R', 'V', 'T')
    val rows =
      List(rowCount) { r ->
        val half =
          CharArray(4) { c ->
            val emptyRoll = rng.nextFloat()
            if (emptyRoll < 0.16f && r > 0) {
              '.'
            } else {
              val maxIdx = (2 + wave / 2).coerceAtMost(palette.lastIndex)
              val minIdx = if (r == 0 && wave >= 2) 3 else 0
              val idx = rng.nextInt(minIdx.coerceAtMost(maxIdx), maxIdx + 1)
              palette[idx]
            }
          }
        val left = String(half)
        val right = left.reversed()
        left + right
      }
    return parseRows(rows)
  }

  fun endlessSpeedForWave(wave: Int): Float = (78f + (wave - 1) * 4.2f).coerceAtMost(112f)

  private fun parseRows(rows: List<String>): List<Brick> {
    val cols = 8
    val sideMargin = 4.2f
    val gap = 1.2f
    val totalGap = gap * (cols - 1)
    val brickWidth = (100f - sideMargin * 2f - totalGap) / cols
    val brickHeight = 4.3f
    val topMargin = 11f

    val bricks = mutableListOf<Brick>()
    var nextId = 1
    rows.forEachIndexed { rowIdx, rowStr ->
      rowStr.take(cols).forEachIndexed { colIdx, ch ->
        if (ch != '.') {
          val (style, hp) =
            when (ch) {
              'C' -> BrickStyle.CYAN to 1
              'E' -> BrickStyle.EMERALD to 1
              'A' -> BrickStyle.AMBER to 1
              'R' -> BrickStyle.CORAL to 1
              'V' -> BrickStyle.VIOLET to 2
              'T' -> BrickStyle.TITANIUM to 3
              'S' -> BrickStyle.STEEL to 99
              else -> BrickStyle.CYAN to 1
            }
          val x = sideMargin + colIdx * (brickWidth + gap) + brickWidth / 2f
          val y = topMargin + rowIdx * (brickHeight + gap) + brickHeight / 2f
          bricks +=
            Brick(
              id = nextId++,
              x = x,
              y = y,
              width = brickWidth,
              height = brickHeight,
              hp = hp,
              maxHp = hp,
              style = style,
            )
        }
      }
    }
    return bricks
  }
}
