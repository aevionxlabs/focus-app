package com.focus.app.alarm

import kotlin.random.Random

enum class MathDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    companion object {
        fun fromString(raw: String?): MathDifficulty {
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EASY
        }
    }
}

enum class MathOperation(val symbol: String) {
    ADD("+"),
    SUBTRACT("−"),
    MULTIPLY("×"),
    DIVIDE("÷")
}

data class MathQuestion(
    val index: Int,
    val prompt: String,
    val answer: Int,
    val difficulty: MathDifficulty
)

object MathChallengeEngine {

    fun resolveDifficultyForStep(
        stepIndex: Int,
        startDifficulty: MathDifficulty,
        smartProgression: Boolean
    ): MathDifficulty {
        if (!smartProgression || stepIndex <= 0) return startDifficulty
        val targetOrdinal = (startDifficulty.ordinal + stepIndex).coerceAtMost(MathDifficulty.HARD.ordinal)
        return MathDifficulty.entries[targetOrdinal]
    }

    fun generateSessionQuestions(
        count: Int = 3,
        startDifficulty: MathDifficulty = MathDifficulty.EASY,
        smartProgression: Boolean = true,
        random: Random = Random.Default
    ): List<MathQuestion> {
        val safeCount = count.coerceIn(1, 15)
        val seenPrompts = mutableSetOf<String>()
        val result = ArrayList<MathQuestion>(safeCount)

        for (i in 0 until safeCount) {
            val level = resolveDifficultyForStep(i, startDifficulty, smartProgression)
            var question: MathQuestion
            var attempts = 0
            do {
                question = generateSingleQuestion(index = i, difficulty = level, random = random)
                attempts++
            } while (!seenPrompts.add(question.prompt) && attempts < 25)
            result.add(question)
        }
        return result
    }

    fun generateSingleQuestion(
        index: Int,
        difficulty: MathDifficulty,
        random: Random = Random.Default
    ): MathQuestion {
        return when (difficulty) {
            MathDifficulty.EASY -> generateEasy(index, random)
            MathDifficulty.MEDIUM -> generateMedium(index, random)
            MathDifficulty.HARD -> generateHard(index, random)
        }
    }

    fun validateAnswer(input: String, expectedAnswer: Int): Boolean {
        val parsed = input.trim().toIntOrNull() ?: return false
        return parsed == expectedAnswer
    }

    private fun generateEasy(index: Int, random: Random): MathQuestion {
        return when (random.nextInt(4)) {
            0 -> { // Addition
                val a = random.nextInt(12, 65)
                val b = random.nextInt(11, 55)
                MathQuestion(index, "$a + $b", a + b, MathDifficulty.EASY)
            }
            1 -> { // Subtraction (always positive)
                val a = random.nextInt(35, 99)
                val b = random.nextInt(11, a - 5)
                MathQuestion(index, "$a − $b", a - b, MathDifficulty.EASY)
            }
            2 -> { // Basic Multiplication
                val a = random.nextInt(3, 13)
                val b = random.nextInt(3, 13)
                MathQuestion(index, "$a × $b", a * b, MathDifficulty.EASY)
            }
            else -> { // Whole-number Division
                val divisor = random.nextInt(2, 13)
                val quotient = random.nextInt(3, 16)
                val dividend = divisor * quotient
                MathQuestion(index, "$dividend ÷ $divisor", quotient, MathDifficulty.EASY)
            }
        }
    }

    private fun generateMedium(index: Int, random: Random): MathQuestion {
        return when (random.nextInt(4)) {
            0 -> { // 3-digit Addition
                val a = random.nextInt(120, 495)
                val b = random.nextInt(115, 485)
                MathQuestion(index, "$a + $b", a + b, MathDifficulty.MEDIUM)
            }
            1 -> { // 3-digit Subtraction
                val a = random.nextInt(340, 960)
                val b = random.nextInt(110, a - 95)
                MathQuestion(index, "$a − $b", a - b, MathDifficulty.MEDIUM)
            }
            2 -> { // Two-digit Multiplication (e.g. 15 × 16, 56 × 19)
                val a = random.nextInt(12, 59)
                val b = random.nextInt(11, 25)
                MathQuestion(index, "$a × $b", a * b, MathDifficulty.MEDIUM)
            }
            else -> { // Larger exact Division (e.g. 864 ÷ 12)
                val divisor = random.nextInt(6, 19)
                val quotient = random.nextInt(14, 52)
                val dividend = divisor * quotient
                MathQuestion(index, "$dividend ÷ $divisor", quotient, MathDifficulty.MEDIUM)
            }
        }
    }

    private fun generateHard(index: Int, random: Random): MathQuestion {
        return when (random.nextInt(5)) {
            0 -> { // Large Addition (e.g. 697 + 908)
                val a = random.nextInt(450, 999)
                val b = random.nextInt(450, 999)
                MathQuestion(index, "$a + $b", a + b, MathDifficulty.HARD)
            }
            1 -> { // Large Subtraction (e.g. 945 - 387)
                val a = random.nextInt(780, 1499)
                val b = random.nextInt(240, a - 180)
                MathQuestion(index, "$a − $b", a - b, MathDifficulty.HARD)
            }
            2 -> { // Larger Multiplication (e.g. 125 × 24)
                val a = random.nextInt(28, 135)
                val b = random.nextInt(13, 34)
                MathQuestion(index, "$a × $b", a * b, MathDifficulty.HARD)
            }
            3 -> { // Challenging whole-number Division
                val divisor = random.nextInt(12, 26)
                val quotient = random.nextInt(22, 85)
                val dividend = divisor * quotient
                MathQuestion(index, "$dividend ÷ $divisor", quotient, MathDifficulty.HARD)
            }
            else -> { // Mixed mental-math: (a × b) ± c
                val a = random.nextInt(12, 26)
                val b = random.nextInt(11, 21)
                val c = random.nextInt(18, 95)
                val product = a * b
                if (random.nextBoolean()) {
                    MathQuestion(index, "($a × $b) + $c", product + c, MathDifficulty.HARD)
                } else {
                    MathQuestion(index, "($a × $b) − $c", product - c, MathDifficulty.HARD)
                }
            }
        }
    }
}
