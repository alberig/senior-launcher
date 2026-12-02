package com.seniorlauncher.midia.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.seniorlauncher.midia.data.model.FamilyBirthday
import com.seniorlauncher.midia.data.model.PersonalMemoryQuestion
import com.seniorlauncher.midia.domain.BrainExerciseEngine
import com.seniorlauncher.midia.domain.BrainExerciseEngine.CognitiveExercise
import com.seniorlauncher.midia.ui.theme.LocalMiDiaColors
import com.seniorlauncher.midia.ui.theme.MiDiaPalette
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * Juego mental diario diseñado en un solo pantallazo SIN scroll:
 * todo el ejercicio y sus botones se adaptan automáticamente a la altura visible
 * para evitar confusión en personas con problemas de memoria y bradipsiquia.
 */
@Composable
fun JuegoMentalScreen(
    seniorName: String,
    brainDoneEpochDays: Set<Long>,
    personalQuestions: List<PersonalMemoryQuestion> = emptyList(),
    birthdays: List<FamilyBirthday> = emptyList(),
    onSpeakText: (String) -> Unit,
    onCompletedDailySession: () -> Unit,
    onBackToToday: () -> Unit
) {
    val extra = LocalMiDiaColors.current
    val today = remember { LocalDate.now() }
    val todayEpoch = today.toEpochDay()
    val daysThisWeek = remember(brainDoneEpochDays, todayEpoch) {
        brainDoneEpochDays.count { it in (todayEpoch - 6)..todayEpoch }
    }

    var roundOffset by rememberSaveable { mutableIntStateOf(0) }
    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    var sessionFinished by rememberSaveable { mutableStateOf(false) }

    val exercises = remember(today, roundOffset, personalQuestions, birthdays) {
        BrainExerciseEngine.generateSession(
            today = today,
            roundOffset = roundOffset,
            personalQuestions = personalQuestions,
            birthdays = birthdays
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (sessionFinished) {
            SessionCompletedCard(
                seniorName = seniorName,
                daysThisWeek = daysThisWeek.coerceAtLeast(1),
                onPlayAnotherRound = {
                    roundOffset += 1
                    currentStep = 0
                    sessionFinished = false
                },
                onBackToToday = onBackToToday,
                modifier = Modifier.fillMaxSize()
            )
            return@Column
        }

        val safeStep = currentStep.coerceIn(0, exercises.lastIndex)
        val exercise = exercises[safeStep]
        var showHint by remember(exercise.id) { mutableStateOf(false) }

        // Cabecera compacta: paso + botones Oír y Pista en la misma franja
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Paso ${safeStep + 1} de ${exercises.size} · Sin prisas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MiDiaPalette.MomGreen,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { onSpeakText(exercise.prompt) },
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, MiDiaPalette.DadBlue),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Escuchar",
                        tint = MiDiaPalette.DadBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Oír",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (extra.isDark) Color.White else MiDiaPalette.DadBlueDarkText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                OutlinedButton(
                    onClick = {
                        showHint = !showHint
                        if (showHint) onSpeakText(exercise.hint)
                    },
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, MiDiaPalette.AmberPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        Icons.Default.Lightbulb,
                        contentDescription = "Pista",
                        tint = MiDiaPalette.AmberPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Pista",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (extra.isDark) MiDiaPalette.DarkAccent else MiDiaPalette.AmberDarkText,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        LinearProgressIndicator(
            progress = { (safeStep + 1).toFloat() / exercises.size.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = MiDiaPalette.MomGreen,
            trackColor = extra.cardBorder
        )

        if (showHint) {
            Surface(
                color = if (extra.isDark) MiDiaPalette.DarkCard else MiDiaPalette.AmberSoft,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, MiDiaPalette.AmberPrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "💡 ${exercise.hint}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (extra.isDark) Color.White else MiDiaPalette.AmberDarkText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        val onAdvanceStep = {
            if (safeStep < exercises.lastIndex) {
                currentStep = safeStep + 1
            } else {
                sessionFinished = true
                onCompletedDailySession()
                val cleanName = seniorName.trim()
                val praise = if (cleanName.isNotEmpty()) {
                    "¡Muy bien hecho, $cleanName! Has terminado tu ejercicio mental de hoy."
                } else {
                    "¡Muy bien hecho! Has terminado tu ejercicio mental de hoy."
                }
                onSpeakText(praise)
            }
        }

        // Área principal adaptativa: ocupa exactamente el resto de la pantalla sin scroll
        when (exercise) {
            is CognitiveExercise.MultipleChoice -> MultipleChoiceExerciseView(
                exercise = exercise,
                isLastStep = safeStep == exercises.lastIndex,
                onSpeakPraise = onSpeakText,
                onNext = onAdvanceStep,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            is CognitiveExercise.NumberOrder -> NumberOrderExerciseView(
                exercise = exercise,
                isLastStep = safeStep == exercises.lastIndex,
                onSpeakPraise = onSpeakText,
                onNext = onAdvanceStep,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            is CognitiveExercise.MemoryPairs -> MemoryPairsExerciseView(
                exercise = exercise,
                isLastStep = safeStep == exercises.lastIndex,
                onSpeakPraise = onSpeakText,
                onNext = onAdvanceStep,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MultipleChoiceExerciseView(
    exercise: CognitiveExercise.MultipleChoice,
    isLastStep: Boolean,
    onSpeakPraise: (String) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalMiDiaColors.current
    var solved by remember(exercise.id) { mutableStateOf(false) }
    var triedWrongIndices by remember(exercise.id) { mutableStateOf(setOf<Int>()) }
    var gentleNote by remember(exercise.id) { mutableStateOf<String?>(null) }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = extra.cardBg),
        border = BorderStroke(2.dp, extra.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = exercise.prompt,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            // 3 botones grandes que se reparten el espacio disponible sin salirse de pantalla
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                exercise.options.forEachIndexed { idx, opt ->
                    val isCorrectOption = idx == exercise.correctIndex
                    val wasTriedWrong = triedWrongIndices.contains(idx)

                    val bgColor = when {
                        solved && isCorrectOption -> MiDiaPalette.MomGreen
                        wasTriedWrong -> if (extra.isDark) Color(0xFF27272A) else Color(0xFFF3F4F6)
                        else -> if (extra.isDark) Color(0xFF23232A) else Color(0xFFFFFBEB)
                    }
                    val contentColor = when {
                        solved && isCorrectOption -> Color.White
                        wasTriedWrong -> extra.secondaryText
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    val borderColor = when {
                        solved && isCorrectOption -> MiDiaPalette.MomGreen
                        wasTriedWrong -> extra.cardBorder
                        else -> MiDiaPalette.AmberPrimary
                    }

                    Button(
                        onClick = {
                            if (solved) return@Button
                            if (isCorrectOption) {
                                solved = true
                                gentleNote = null
                                onSpeakPraise(exercise.praiseMessage)
                            } else {
                                triedWrongIndices = triedWrongIndices + idx
                                gentleNote = "Casi... prueba tranquilamente con otra opción."
                            }
                        },
                        enabled = !wasTriedWrong,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = bgColor,
                            contentColor = contentColor,
                            disabledContainerColor = bgColor,
                            disabledContentColor = contentColor
                        ),
                        border = BorderStroke(2.dp, borderColor),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = opt.emoji, fontSize = 26.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (gentleNote != null && !solved) {
                Text(
                    text = gentleNote!!,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (extra.isDark) MiDiaPalette.DarkAccent else MiDiaPalette.AmberDarkText,
                    maxLines = 2
                )
            }

            if (solved) {
                CompactNextBar(
                    praise = exercise.praiseMessage,
                    isLastStep = isLastStep,
                    onNext = onNext
                )
            }
        }
    }
}

@Composable
private fun NumberOrderExerciseView(
    exercise: CognitiveExercise.NumberOrder,
    isLastStep: Boolean,
    onSpeakPraise: (String) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalMiDiaColors.current
    var pickedNumbers by remember(exercise.id) { mutableStateOf(listOf<Int>()) }
    var gentleNote by remember(exercise.id) { mutableStateOf<String?>(null) }
    val solved = pickedNumbers.size == exercise.sortedNumbers.size

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = extra.cardBg),
        border = BorderStroke(2.dp, extra.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = exercise.prompt,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Surface(
                color = if (extra.isDark) Color(0xFF1F2937) else MiDiaPalette.MomGreenSoft,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val chosenLabel = if (pickedNumbers.isEmpty()) {
                    "Toca primero el más pequeño..."
                } else {
                    "Ordenados: ${pickedNumbers.joinToString(" → ")}"
                }
                Text(
                    text = chosenLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (extra.isDark) Color(0xFF86EFAC) else MiDiaPalette.MomGreenDarkText,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Cuadrícula 2x2 adaptativa
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                exercise.displayNumbers.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { num ->
                            val alreadyPicked = pickedNumbers.contains(num)
                            Button(
                                onClick = {
                                    if (alreadyPicked || solved) return@Button
                                    val expectedNext = exercise.sortedNumbers[pickedNumbers.size]
                                    if (num == expectedNext) {
                                        val updated = pickedNumbers + num
                                        pickedNumbers = updated
                                        gentleNote = null
                                        if (updated.size == exercise.sortedNumbers.size) {
                                            onSpeakPraise(exercise.praiseMessage)
                                        }
                                    } else {
                                        gentleNote = "Hay un número más pequeño todavía que el $num."
                                    }
                                },
                                enabled = !alreadyPicked,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                shape = RoundedCornerShape(18.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (alreadyPicked) MiDiaPalette.MomGreen else MiDiaPalette.DadBlue,
                                    contentColor = Color.White,
                                    disabledContainerColor = MiDiaPalette.MomGreen.copy(alpha = 0.35f),
                                    disabledContentColor = if (extra.isDark) Color.White else MiDiaPalette.MomGreenDarkText
                                )
                            ) {
                                Text(
                                    text = num.toString(),
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (gentleNote != null && !solved) {
                Text(
                    text = gentleNote!!,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (extra.isDark) MiDiaPalette.DarkAccent else MiDiaPalette.AmberDarkText,
                    maxLines = 2
                )
            }

            if (solved) {
                CompactNextBar(
                    praise = exercise.praiseMessage,
                    isLastStep = isLastStep,
                    onNext = onNext
                )
            }
        }
    }
}

@Composable
private fun MemoryPairsExerciseView(
    exercise: CognitiveExercise.MemoryPairs,
    isLastStep: Boolean,
    onSpeakPraise: (String) -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalMiDiaColors.current
    var inPreviewPhase by remember(exercise.id) { mutableStateOf(true) }
    var peekingAll by remember(exercise.id) { mutableStateOf(false) }
    var matchedPairIds by remember(exercise.id) { mutableStateOf(setOf<Int>()) }
    var openUids by remember(exercise.id) { mutableStateOf(listOf<Int>()) }
    var isWaitingMismatch by remember(exercise.id) { mutableStateOf(false) }

    val totalPairs = exercise.cards.map { it.pairId }.distinct().size
    val solved = matchedPairIds.size == totalPairs

    LaunchedEffect(openUids) {
        if (openUids.size == 2) {
            val first = exercise.cards.first { it.uid == openUids[0] }
            val second = exercise.cards.first { it.uid == openUids[1] }
            if (first.pairId == second.pairId) {
                val updated = matchedPairIds + first.pairId
                matchedPairIds = updated
                openUids = emptyList()
                if (updated.size == totalPairs) {
                    onSpeakPraise(exercise.praiseMessage)
                }
            } else {
                isWaitingMismatch = true
                delay(2400L)
                openUids = emptyList()
                isWaitingMismatch = false
            }
        }
    }

    LaunchedEffect(peekingAll) {
        if (peekingAll) {
            delay(3000L)
            peekingAll = false
        }
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = extra.cardBg),
        border = BorderStroke(2.dp, extra.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (inPreviewPhase) {
                        "Mira bien las 3 parejas y pulsa Empezar"
                    } else {
                        "Parejas encontradas: ${matchedPairIds.size} de $totalPairs"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (inPreviewPhase) MaterialTheme.colorScheme.onSurface else MiDiaPalette.MomGreen,
                    maxLines = 2,
                    modifier = Modifier.weight(1f)
                )
                if (!inPreviewPhase && !solved) {
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { if (!peekingAll && !isWaitingMismatch) peekingAll = true },
                        modifier = Modifier.height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Vistazo", fontSize = 14.sp, maxLines = 1, softWrap = false)
                    }
                }
            }

            // Cuadrícula 3x2 adaptativa que siempre cabe en un solo pantallazo
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                exercise.cards.chunked(2).forEach { rowCards ->
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowCards.forEach { card ->
                            val isMatched = matchedPairIds.contains(card.pairId)
                            val isRevealed = inPreviewPhase || peekingAll || isMatched || openUids.contains(card.uid)

                            val bgColor = when {
                                isMatched -> if (extra.isDark) Color(0xFF14532D) else MiDiaPalette.MomGreenSoft
                                isRevealed -> if (extra.isDark) Color(0xFF27272A) else Color(0xFFFFFBEB)
                                else -> MiDiaPalette.AmberPrimary
                            }
                            val borderColor = when {
                                isMatched -> MiDiaPalette.MomGreen
                                isRevealed -> MiDiaPalette.AmberPrimary
                                else -> MiDiaPalette.AmberDarkText
                            }

                            Button(
                                onClick = {
                                    if (inPreviewPhase || peekingAll || isWaitingMismatch || isMatched) return@Button
                                    if (openUids.contains(card.uid) || openUids.size >= 2) return@Button
                                    openUids = openUids + card.uid
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = bgColor,
                                    contentColor = if (isRevealed) MaterialTheme.colorScheme.onSurface else Color.White
                                ),
                                border = BorderStroke(2.dp, borderColor),
                                contentPadding = PaddingValues(4.dp)
                            ) {
                                if (isRevealed) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(text = card.emoji, fontSize = 28.sp)
                                        Text(
                                            text = card.label,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (isMatched) {
                                                if (extra.isDark) Color(0xFF86EFAC) else MiDiaPalette.MomGreenDarkText
                                            } else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "?",
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (inPreviewPhase) {
                Button(
                    onClick = { inPreviewPhase = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MiDiaPalette.MomGreen,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Empezar a buscar parejas",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (solved) {
                CompactNextBar(
                    praise = exercise.praiseMessage,
                    isLastStep = isLastStep,
                    onNext = onNext
                )
            }
        }
    }
}

@Composable
private fun CompactNextBar(
    praise: String,
    isLastStep: Boolean,
    onNext: () -> Unit
) {
    val extra = LocalMiDiaColors.current
    Surface(
        color = if (extra.isDark) Color(0xFF14532D) else MiDiaPalette.MomGreenSoft,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(2.dp, MiDiaPalette.MomGreen),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MiDiaPalette.MomGreen,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = praise,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (extra.isDark) Color(0xFF86EFAC) else MiDiaPalette.MomGreenDarkText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MiDiaPalette.MomGreen,
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (isLastStep) "Terminar juego de hoy 🎉" else "Siguiente ejercicio",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    softWrap = false
                )
                if (!isLastStep) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun SessionCompletedCard(
    seniorName: String,
    daysThisWeek: Int,
    onPlayAnotherRound: () -> Unit,
    onBackToToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalMiDiaColors.current
    val namePart = seniorName.trim().takeIf { it.isNotEmpty() }?.let { ", $it" } ?: ""

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (extra.isDark) MiDiaPalette.DarkCard else MiDiaPalette.MomGreenSoft
        ),
        border = BorderStroke(3.dp, MiDiaPalette.MomGreen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = MiDiaPalette.GoldBirthday,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = "¡Muy bien hecho$namePart!",
                style = MaterialTheme.typography.headlineMedium,
                color = if (extra.isDark) Color(0xFF86EFAC) else MiDiaPalette.MomGreenDarkText,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Has completado tu ejercicio mental de hoy con calma y acierto.",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Surface(
                color = if (extra.isDark) Color(0xFF1F2937) else Color.White,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "⭐ Esta semana has entrenado $daysThisWeek ${if (daysThisWeek == 1) "día" else "días"}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPlayAnotherRound,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MiDiaPalette.AmberPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Jugar otra ronda nueva", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onBackToToday,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(2.dp, MiDiaPalette.MomGreen)
                ) {
                    Text(
                        text = "Volver a Hoy",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (extra.isDark) Color(0xFF86EFAC) else MiDiaPalette.MomGreenDarkText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
