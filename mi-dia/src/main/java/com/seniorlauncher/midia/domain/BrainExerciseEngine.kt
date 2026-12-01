package com.seniorlauncher.midia.domain

import java.time.LocalDate
import kotlin.random.Random

/**
 * Motor de estimulación cognitiva diaria adaptado a personas mayores con problemas
 * de memoria y bradipsiquia (procesamiento más pausado):
 * - Cero cronómetros ni prisas.
 * - Sesiones cortas y variadas cada día (3 ejercicios rápidos + 1 pareja de memoria visual).
 * - Opciones claras, cotidianas y cercanas a la cultura española.
 */
object BrainExerciseEngine {

    sealed class CognitiveExercise {
        abstract val id: String
        abstract val categoryTitle: String
        abstract val prompt: String
        abstract val hint: String

        /**
         * Pregunta de 3 opciones grandes (refrán, memoria cotidiana o categoría).
         */
        data class MultipleChoice(
            override val id: String,
            override val categoryTitle: String,
            override val prompt: String,
            override val hint: String,
            val options: List<ChoiceOption>,
            val correctIndex: Int,
            val praiseMessage: String
        ) : CognitiveExercise()

        /**
         * Tocar 4 números grandes en orden de menor a mayor (atención tranquila).
         */
        data class NumberOrder(
            override val id: String,
            override val categoryTitle: String,
            override val prompt: String,
            override val hint: String,
            val displayNumbers: List<Int>,
            val sortedNumbers: List<Int>,
            val praiseMessage: String
        ) : CognitiveExercise()

        /**
         * Juego de 3 parejas (6 cartas grandes con dibujo + palabra) sin prisa.
         */
        data class MemoryPairs(
            override val id: String,
            override val categoryTitle: String,
            override val prompt: String,
            override val hint: String,
            val cards: List<MemoryPairCard>,
            val praiseMessage: String
        ) : CognitiveExercise()
    }

    data class ChoiceOption(
        val emoji: String,
        val label: String
    )

    data class MemoryPairCard(
        val uid: Int,
        val pairId: Int,
        val emoji: String,
        val label: String
    )

    private data class ProverbQuestion(
        val sentence: String,
        val correct: ChoiceOption,
        val distractors: List<ChoiceOption>,
        val hint: String
    )

    private data class OddOneOutQuestion(
        val prompt: String,
        val oddOne: ChoiceOption,
        val groupItems: List<ChoiceOption>,
        val hint: String,
        val praise: String
    )

    private data class DailyLogicQuestion(
        val prompt: String,
        val correct: ChoiceOption,
        val distractors: List<ChoiceOption>,
        val hint: String,
        val praise: String
    )

    private val proverbBank = listOf(
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"Al mal tiempo, buena...\"",
            correct = ChoiceOption("😊", "Cara"),
            distractors = listOf(ChoiceOption("🌧️", "Nube"), ChoiceOption("👟", "Suela")),
            hint = "Es la expresión alegre con la que miramos los días difíciles."
        ),
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"A quien madruga, Dios le...\"",
            correct = ChoiceOption("🤝", "Ayuda"),
            distractors = listOf(ChoiceOption("😴", "Duerme"), ChoiceOption("🍲", "Cocina")),
            hint = "Significa echar una mano a quien se levanta temprano."
        ),
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"Quien tiene un amigo, tiene un...\"",
            correct = ChoiceOption("💎", "Tesoro"),
            distractors = listOf(ChoiceOption("🕰️", "Reloj"), ChoiceOption("🪴", "Jardín")),
            hint = "Algo muy valioso que se guarda con cariño."
        ),
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"En abril, aguas...\"",
            correct = ChoiceOption("💧", "Mil"),
            distractors = listOf(ChoiceOption("🔥", "Sol"), ChoiceOption("❄️", "Hielo")),
            hint = "Es un número grande que rima con abril."
        ),
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"Barriga llena, corazón...\"",
            correct = ChoiceOption("💛", "Contento"),
            distractors = listOf(ChoiceOption("🥶", "Frío"), ChoiceOption("🏃", "Rápido")),
            hint = "Cómo nos sentimos después de una buena comida."
        ),
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"Más vale tarde que...\"",
            correct = ChoiceOption("⏳", "Nunca"),
            distractors = listOf(ChoiceOption("🌅", "Pronto"), ChoiceOption("🌙", "Noche")),
            hint = "Significa que siempre estamos a tiempo."
        ),
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"Quien canta, su mal...\"",
            correct = ChoiceOption("🎵", "Espanta"),
            distractors = listOf(ChoiceOption("📦", "Guarda"), ChoiceOption("📖", "Escribe")),
            hint = "Rima con canta y significa alejar las penas."
        ),
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"Obras son amores y no buenas...\"",
            correct = ChoiceOption("💬", "Razones"),
            distractors = listOf(ChoiceOption("🍞", "Meriendas"), ChoiceOption("🪑", "Sillas")),
            hint = "Rima con amores; son las palabras sin hechos."
        ),
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"No por mucho madrugar, amanece más...\"",
            correct = ChoiceOption("☀️", "Temprano"),
            distractors = listOf(ChoiceOption("🌧️", "Mojado"), ChoiceOption("❄️", "Helado")),
            hint = "Lo contrario de tarde."
        ),
        ProverbQuestion(
            sentence = "Completa el refrán:\n\"Tras la tempestad, siempre llega la...\"",
            correct = ChoiceOption("🕊️", "Calma"),
            distractors = listOf(ChoiceOption("⚡", "Prisa"), ChoiceOption("🥁", "Bulla")),
            hint = "Tranquilidad y sosiego después de la tormenta."
        )
    )

    private val oddOneOutBank = listOf(
        OddOneOutQuestion(
            prompt = "¿Cuál de estos NO es una fruta?",
            oddOne = ChoiceOption("👟", "Zapato"),
            groupItems = listOf(ChoiceOption("🍎", "Manzana"), ChoiceOption("🍊", "Naranja")),
            hint = "Dos se comen de postre y uno se pone en los pies.",
            praise = "¡Exacto! El zapato no es una fruta."
        ),
        OddOneOutQuestion(
            prompt = "¿Cuál de estos NO es un animal?",
            oddOne = ChoiceOption("🪑", "Silla"),
            groupItems = listOf(ChoiceOption("🐶", "Perro"), ChoiceOption("🐱", "Gato")),
            hint = "Uno es un mueble donde nos sentamos.",
            praise = "¡Muy bien! La silla es un mueble."
        ),
        OddOneOutQuestion(
            prompt = "¿Cuál de estos NO se usa para la lluvia o el frío?",
            oddOne = ChoiceOption("🕶️", "Gafas de sol"),
            groupItems = listOf(ChoiceOption("☂️", "Paraguas"), ChoiceOption("🧣", "Bufanda")),
            hint = "Uno se usa sobre todo en días muy soleados.",
            praise = "¡Estupendo! Las gafas de sol son para días luminosos."
        ),
        OddOneOutQuestion(
            prompt = "¿Cuál de estos NO está normalmente en la cocina?",
            oddOne = ChoiceOption("🛏️", "Cama"),
            groupItems = listOf(ChoiceOption("🍳", "Sartén"), ChoiceOption("☕", "Taza")),
            hint = "En uno dormimos por la noche.",
            praise = "¡Perfecto! La cama está en el dormitorio."
        ),
        OddOneOutQuestion(
            prompt = "¿Cuál de estos NO es un medio de transporte?",
            oddOne = ChoiceOption("🍞", "Pan"),
            groupItems = listOf(ChoiceOption("🚌", "Autobús"), ChoiceOption("🚂", "Tren")),
            hint = "Uno se compra en la panadería.",
            praise = "¡Genial! El pan se come, no nos lleva de viaje."
        ),
        OddOneOutQuestion(
            prompt = "¿Cuál de estos NO es una flor o planta?",
            oddOne = ChoiceOption("🕰️", "Reloj"),
            groupItems = listOf(ChoiceOption("🌹", "Rosa"), ChoiceOption("🌻", "Girasol")),
            hint = "Uno nos sirve para mirar la hora.",
            praise = "¡Muy bien visto! El reloj nos da la hora."
        ),
        OddOneOutQuestion(
            prompt = "¿Cuál de estos NO se toma de desayuno?",
            oddOne = ChoiceOption("🔑", "Llave"),
            groupItems = listOf(ChoiceOption("🥛", "Leche"), ChoiceOption("🥐", "Magdalena")),
            hint = "Una sirve para abrir la puerta de casa.",
            praise = "¡Acertaste! La llave es para abrir la puerta."
        )
    )

    private val dailyLogicBank = listOf(
        DailyLogicQuestion(
            prompt = "Si quieres hacer una tortilla española, ¿qué ingrediente es imprescindible?",
            correct = ChoiceOption("🥚", "Huevos y patatas"),
            distractors = listOf(ChoiceOption("🍓", "Fresas"), ChoiceOption("🧼", "Jabón")),
            hint = "Piensa en lo que siempre se bate en un bol para la tortilla.",
            praise = "¡Claro que sí! Huevos y patatas, qué rica."
        ),
        DailyLogicQuestion(
            prompt = "Cuando salimos a la calle y está lloviendo fuerte, ¿qué cogemos?",
            correct = ChoiceOption("☂️", "El paraguas"),
            distractors = listOf(ChoiceOption("🏖️", "La toalla de playa"), ChoiceOption("🍳", "Una sartén")),
            hint = "Nos protege la cabeza del agua.",
            praise = "¡Muy bien! Con el paraguas no nos mojamos."
        ),
        DailyLogicQuestion(
            prompt = "¿En qué estación del año suele hacer más calor y vamos más fresquitos?",
            correct = ChoiceOption("☀️", "Verano"),
            distractors = listOf(ChoiceOption("❄️", "Invierno"), ChoiceOption("🍂", "Otoño")),
            hint = "Son los meses de julio y agosto.",
            praise = "¡Exacto! En verano hace más calor."
        ),
        DailyLogicQuestion(
            prompt = "¿Qué fiesta celebramos en España la noche del 5 al 6 de enero con roscón?",
            correct = ChoiceOption("👑", "Los Reyes Magos"),
            distractors = listOf(ChoiceOption("🎃", "Todos los Santos"), ChoiceOption("🏖️", "San Juan")),
            hint = "Melchor, Gaspar y Baltasar.",
            praise = "¡Qué bien! El Día de los Reyes Magos."
        ),
        DailyLogicQuestion(
            prompt = "Si tienes frío en las manos en invierno, ¿qué te pones?",
            correct = ChoiceOption("🧤", "Unos guantes"),
            distractors = listOf(ChoiceOption("🕶️", "Gafas de sol"), ChoiceOption("🩴", "Chanclas")),
            hint = "Cubren cada dedo para mantenerlos calentitos.",
            praise = "¡Perfecto! Unos guantes bien calentitos."
        ),
        DailyLogicQuestion(
            prompt = "¿Qué usamos para coser un botón que se ha soltado?",
            correct = ChoiceOption("🪡", "Aguja e hilo"),
            distractors = listOf(ChoiceOption("🔨", "Un martillo"), ChoiceOption("🥄", "Una cuchara")),
            hint = "Se guarda siempre en el costurero.",
            praise = "¡Muy bien! Aguja e hilo del costurero."
        )
    )

    private val pairSymbolPool = listOf(
        ChoiceOption("🌻", "Girasol"),
        ChoiceOption("☕", "Café"),
        ChoiceOption("🐱", "Gato"),
        ChoiceOption("🍊", "Naranja"),
        ChoiceOption("🏠", "Casa"),
        ChoiceOption("🎸", "Guitarra"),
        ChoiceOption("🍓", "Fresa"),
        ChoiceOption("🐶", "Perro"),
        ChoiceOption("🌹", "Rosa"),
        ChoiceOption("🍞", "Pan"),
        ChoiceOption("🦋", "Mariposa"),
        ChoiceOption("☂️", "Paraguas")
    )

    /**
     * Genera la sesión diaria tranquila (4 mini-retos variados:
     * 1 refrán, 1 categoría visual, 1 orden de números tranquilo y 1 juego de 3 parejas).
     * Con `roundOffset = 0` devuelve la sesión fija del día; si quiere jugar otra ronda, `roundOffset > 0`.
     */
    fun generateSession(
        today: LocalDate = LocalDate.now(),
        roundOffset: Int = 0
    ): List<CognitiveExercise> {
        val seed = today.toEpochDay() * 9973L + roundOffset * 541L
        val rng = Random(seed)

        // 1. Refrán familiar
        val proverb = proverbBank[rng.nextInt(proverbBank.size)]
        val proverbOptions = (listOf(proverb.correct) + proverb.distractors).shuffled(rng)
        val ex1 = CognitiveExercise.MultipleChoice(
            id = "proverb_${today}_$roundOffset",
            categoryTitle = "1 · Memoria de refranes",
            prompt = proverb.sentence,
            hint = proverb.hint,
            options = proverbOptions,
            correctIndex = proverbOptions.indexOf(proverb.correct),
            praiseMessage = "¡Muy bien! Qué memoria tienes para los refranes."
        )

        // 2. Atención visual (o lógica cotidiana alternando)
        val ex2 = if ((today.toEpochDay() + roundOffset) % 2L == 0L) {
            val odd = oddOneOutBank[rng.nextInt(oddOneOutBank.size)]
            val opts = (listOf(odd.oddOne) + odd.groupItems).shuffled(rng)
            CognitiveExercise.MultipleChoice(
                id = "odd_${today}_$roundOffset",
                categoryTitle = "2 · Ojo atento",
                prompt = odd.prompt,
                hint = odd.hint,
                options = opts,
                correctIndex = opts.indexOf(odd.oddOne),
                praiseMessage = odd.praise
            )
        } else {
            val logic = dailyLogicBank[rng.nextInt(dailyLogicBank.size)]
            val opts = (listOf(logic.correct) + logic.distractors).shuffled(rng)
            CognitiveExercise.MultipleChoice(
                id = "logic_${today}_$roundOffset",
                categoryTitle = "2 · Vida cotidiana",
                prompt = logic.prompt,
                hint = logic.hint,
                options = opts,
                correctIndex = opts.indexOf(logic.correct),
                praiseMessage = logic.praise
            )
        }

        // 3. Ordenar 4 números sencillos de menor a mayor (sin prisa)
        val nums = mutableSetOf<Int>()
        while (nums.size < 4) {
            nums.add(rng.nextInt(1, 30))
        }
        val sorted = nums.sorted()
        var shuffledNums = sorted.shuffled(rng)
        if (shuffledNums == sorted) {
            shuffledNums = sorted.reversed()
        }
        val ex3 = CognitiveExercise.NumberOrder(
            id = "order_${today}_$roundOffset",
            categoryTitle = "3 · Orden tranquilo",
            prompt = "Toca los números en orden, empezando por el más pequeño:",
            hint = "Fíjate bien: busca primero el número más pequeñito de los cuatro.",
            displayNumbers = shuffledNums,
            sortedNumbers = sorted,
            praiseMessage = "¡Genial! Los has ordenado todos sin equivocarte."
        )

        // 4. Memoria de 3 parejas (6 cartas grandes)
        val chosenSymbols = pairSymbolPool.shuffled(rng).take(3)
        val rawCards = mutableListOf<MemoryPairCard>()
        var uidCounter = 0
        chosenSymbols.forEachIndexed { idx, sym ->
            rawCards.add(MemoryPairCard(uidCounter++, idx, sym.emoji, sym.label))
            rawCards.add(MemoryPairCard(uidCounter++, idx, sym.emoji, sym.label))
        }
        val ex4 = CognitiveExercise.MemoryPairs(
            id = "pairs_${today}_$roundOffset",
            categoryTitle = "4 · Encuentra las 3 parejas",
            prompt = "Destapa dos cartas cada vez hasta encontrar las 3 parejas iguales.",
            hint = "Sin ninguna prisa: las cartas se quedan a la vista un buen rato para ayudarte a recordar.",
            cards = rawCards.shuffled(rng),
            praiseMessage = "¡Bravo! Has encontrado todas las parejas."
        )

        return listOf(ex1, ex2, ex3, ex4)
    }
}
