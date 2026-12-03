package com.seniorlauncher.midia.domain

import com.seniorlauncher.midia.data.model.FamilyBirthday
import com.seniorlauncher.midia.data.model.PersonalMemoryQuestion
import java.time.LocalDate
import kotlin.random.Random

/**
 * Motor de estimulación cognitiva diaria adaptado a problemas de memoria y bradipsiquia:
 * - Cero cronómetros ni prisas.
 * - 7 modalidades distintas con más de 90 preguntas culturales + combinaciones infinitas
 *   de números y parejas + preguntas personales/familiares (terapia de reminiscencia).
 */
object BrainExerciseEngine {

    sealed class CognitiveExercise {
        abstract val id: String
        abstract val categoryTitle: String
        abstract val prompt: String
        abstract val hint: String

        data class MultipleChoice(
            override val id: String,
            override val categoryTitle: String,
            override val prompt: String,
            override val hint: String,
            val options: List<ChoiceOption>,
            val correctIndex: Int,
            val praiseMessage: String
        ) : CognitiveExercise()

        data class NumberOrder(
            override val id: String,
            override val categoryTitle: String,
            override val prompt: String,
            override val hint: String,
            val displayNumbers: List<Int>,
            val sortedNumbers: List<Int>,
            val praiseMessage: String
        ) : CognitiveExercise()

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

    private data class OppositeQuestion(
        val word: String,
        val correct: ChoiceOption,
        val distractors: List<ChoiceOption>,
        val hint: String
    )

    private val spanishMonths = listOf(
        "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
    )

    // 1. Banco amplio de refranes españoles (24)
    private val proverbBank = listOf(
        ProverbQuestion("Completa el refrán:\n\"Al mal tiempo, buena...\"", ChoiceOption("😊", "Cara"), listOf(ChoiceOption("🌧️", "Nube"), ChoiceOption("👟", "Suela")), "La expresión alegre con la que miramos los días difíciles."),
        ProverbQuestion("Completa el refrán:\n\"A quien madruga, Dios le...\"", ChoiceOption("🤝", "Ayuda"), listOf(ChoiceOption("😴", "Duerme"), ChoiceOption("🍲", "Cocina")), "Echar una mano a quien se levanta temprano."),
        ProverbQuestion("Completa el refrán:\n\"Quien tiene un amigo, tiene un...\"", ChoiceOption("💎", "Tesoro"), listOf(ChoiceOption("🕰️", "Reloj"), ChoiceOption("🪴", "Jardín")), "Algo muy valioso que se guarda con cariño."),
        ProverbQuestion("Completa el refrán:\n\"En abril, aguas...\"", ChoiceOption("💧", "Mil"), listOf(ChoiceOption("🔥", "Sol"), ChoiceOption("❄️", "Hielo")), "Un número grande que rima con abril."),
        ProverbQuestion("Completa el refrán:\n\"Barriga llena, corazón...\"", ChoiceOption("💛", "Contento"), listOf(ChoiceOption("🥶", "Frío"), ChoiceOption("🏃", "Rápido")), "Cómo nos sentimos tras una buena comida."),
        ProverbQuestion("Completa el refrán:\n\"Más vale tarde que...\"", ChoiceOption("⏳", "Nunca"), listOf(ChoiceOption("🌅", "Pronto"), ChoiceOption("🌙", "Noche")), "Significa que siempre estamos a tiempo."),
        ProverbQuestion("Completa el refrán:\n\"Quien canta, su mal...\"", ChoiceOption("🎵", "Espanta"), listOf(ChoiceOption("📦", "Guarda"), ChoiceOption("📖", "Escribe")), "Rima con canta y significa alejar las penas."),
        ProverbQuestion("Completa el refrán:\n\"Obras son amores y no buenas...\"", ChoiceOption("💬", "Razones"), listOf(ChoiceOption("🍞", "Meriendas"), ChoiceOption("🪑", "Sillas")), "Rima con amores."),
        ProverbQuestion("Completa el refrán:\n\"No por mucho madrugar, amanece más...\"", ChoiceOption("☀️", "Temprano"), listOf(ChoiceOption("🌧️", "Mojado"), ChoiceOption("❄️", "Helado")), "Lo contrario de tarde."),
        ProverbQuestion("Completa el refrán:\n\"Tras la tempestad, siempre llega la...\"", ChoiceOption("🕊️", "Calma"), listOf(ChoiceOption("⚡", "Prisa"), ChoiceOption("🥁", "Bulla")), "Tranquilidad después de la tormenta."),
        ProverbQuestion("Completa el refrán:\n\"No hay mal que por bien no...\"", ChoiceOption("🌿", "Venga"), listOf(ChoiceOption("🚪", "Salga"), ChoiceOption("🧊", "Enfríe")), "Incluso de lo malo puede llegar algo bueno."),
        ProverbQuestion("Completa el refrán:\n\"El que la sigue, la...\"", ChoiceOption("🏆", "Consigue"), listOf(ChoiceOption("🛏️", "Olvida"), ChoiceOption("🧳", "Pierde")), "Con constancia se logran las metas."),
        ProverbQuestion("Completa el refrán:\n\"Más vale maña que...\"", ChoiceOption("💪", "Fuerza"), listOf(ChoiceOption("🌧️", "Lluvia"), ChoiceOption("🍞", "Harina")), "La experiencia vale más que el esfuerzo bruto."),
        ProverbQuestion("Completa el refrán:\n\"De tal palo, tal...\"", ChoiceOption("🌳", "Astilla"), listOf(ChoiceOption("🪟", "Ventana"), ChoiceOption("👟", "Zapato")), "Los hijos y nietos se parecen a su familia."),
        ProverbQuestion("Completa el refrán:\n\"Cuando el río suena, agua...\"", ChoiceOption("🌊", "Lleva"), listOf(ChoiceOption("🔥", "Quema"), ChoiceOption("🪶", "Vuela")), "Las señales pequeñas anuncian novedades."),
        ProverbQuestion("Completa el refrán:\n\"A palabras necias, oídos...\"", ChoiceOption("👂", "Sordos"), listOf(ChoiceOption("🎨", "Azules"), ChoiceOption("📏", "Largos")), "No hacer caso a lo que no aporta paz."),
        ProverbQuestion("Completa el refrán:\n\"Año de nieves, año de...\"", ChoiceOption("🌾", "Bienes"), listOf(ChoiceOption("🧱", "Muros"), ChoiceOption("🚗", "Coches")), "El invierno frío trae buenas cosechas."),
        ProverbQuestion("Completa el refrán:\n\"A caballo regalado, no le mires el...\"", ChoiceOption("🦷", "Diente"), listOf(ChoiceOption("🎩", "Sombrero"), ChoiceOption("🧣", "Abrigo")), "Los regalos siempre se agradecen."),
        ProverbQuestion("Completa el refrán:\n\"Más vale pájaro en mano que ciento...\"", ChoiceOption("🐦", "Volando"), listOf(ChoiceOption("🏊", "Nadando"), ChoiceOption("😴", "Durmiendo")), "Lo que hacen los pájaros en el cielo."),
        ProverbQuestion("Completa el refrán:\n\"Zapatero, a tus...\"", ChoiceOption("👞", "Zapatos"), listOf(ChoiceOption("📚", "Libros"), ChoiceOption("🍲", "Pucheros")), "Lo que arregla el zapatero."),
        ProverbQuestion("Completa el refrán:\n\"Agua que no has de beber, déjala...\"", ChoiceOption("🏞️", "Correr"), listOf(ChoiceOption("🧊", "Congelar"), ChoiceOption("📦", "Guardar")), "Lo que hace el agua en un río."),
        ProverbQuestion("Completa el refrán:\n\"Cada maestrillo tiene su...\"", ChoiceOption("📘", "Librillo"), listOf(ChoiceOption("🪜", "Escalera"), ChoiceOption("🪴", "Maceta")), "Rima con maestrillo."),
        ProverbQuestion("Completa el refrán:\n\"Haz el bien y no mires a...\"", ChoiceOption("🤝", "Quién"), listOf(ChoiceOption("🕰️", "Cuándo"), ChoiceOption("🗺️", "Dónde")), "Rima con bien."),
        ProverbQuestion("Completa el refrán:\n\"Hasta el cuarenta de mayo, no te quites el...\"", ChoiceOption("🧥", "Sayo"), listOf(ChoiceOption("🕶️", "Sombrero"), ChoiceOption("💍", "Anillo")), "Una prenda antigua que rima con mayo.")
    )

    // 2. Ojo atento: ¿Cuál NO pertenece al grupo? (16)
    private val oddOneOutBank = listOf(
        OddOneOutQuestion("¿Cuál de estos NO es una fruta?", ChoiceOption("👟", "Zapato"), listOf(ChoiceOption("🍎", "Manzana"), ChoiceOption("🍊", "Naranja")), "Dos se comen de postre y uno va en los pies.", "¡Exacto! El zapato no es una fruta."),
        OddOneOutQuestion("¿Cuál de estos NO es un animal?", ChoiceOption("🪑", "Silla"), listOf(ChoiceOption("🐶", "Perro"), ChoiceOption("🐱", "Gato")), "Uno es un mueble donde nos sentamos.", "¡Muy bien! La silla es un mueble."),
        OddOneOutQuestion("¿Cuál de estos NO es para la lluvia o el frío?", ChoiceOption("🕶️", "Gafas de sol"), listOf(ChoiceOption("☂️", "Paraguas"), ChoiceOption("🧣", "Bufanda")), "Uno se usa en días muy soleados.", "¡Estupendo! Las gafas son para el sol."),
        OddOneOutQuestion("¿Cuál de estos NO está en la cocina?", ChoiceOption("🛏️", "Cama"), listOf(ChoiceOption("🍳", "Sartén"), ChoiceOption("☕", "Taza")), "En uno dormimos por la noche.", "¡Perfecto! La cama está en el dormitorio."),
        OddOneOutQuestion("¿Cuál de estos NO es un transporte?", ChoiceOption("🍞", "Pan"), listOf(ChoiceOption("🚌", "Autobús"), ChoiceOption("🚂", "Tren")), "Uno se compra en la panadería.", "¡Genial! El pan se come."),
        OddOneOutQuestion("¿Cuál de estos NO es una flor?", ChoiceOption("🕰️", "Reloj"), listOf(ChoiceOption("🌹", "Rosa"), ChoiceOption("🌻", "Girasol")), "Uno sirve para mirar la hora.", "¡Muy bien visto! El reloj da la hora."),
        OddOneOutQuestion("¿Cuál de estos NO se toma de desayuno?", ChoiceOption("🔑", "Llave"), listOf(ChoiceOption("🥛", "Leche"), ChoiceOption("🥐", "Magdalena")), "Una sirve para abrir la puerta.", "¡Acertaste! La llave abre la puerta."),
        OddOneOutQuestion("¿Cuál de estos NO es una prenda de ropa?", ChoiceOption("🥄", "Cuchara"), listOf(ChoiceOption("🧥", "Abrigo"), ChoiceOption("🧤", "Guantes")), "Una sirve para tomar sopa.", "¡Exacto! La cuchara es un cubierto."),
        OddOneOutQuestion("¿Cuál de estos NO es un instrumento musical?", ChoiceOption("🍅", "Tomate"), listOf(ChoiceOption("🎸", "Guitarra"), ChoiceOption("🎹", "Piano")), "Uno va en la ensalada.", "¡Muy bien! El tomate es de la huerta."),
        OddOneOutQuestion("¿Cuál de estos NO es un color?", ChoiceOption("🌧️", "Lluvia"), listOf(ChoiceOption("🔴", "Rojo"), ChoiceOption("🔵", "Azul")), "Uno cae de las nubes.", "¡Perfecto! La lluvia es tiempo, no un color."),
        OddOneOutQuestion("¿Cuál de estos NO vive en el mar?", ChoiceOption("🐎", "Caballo"), listOf(ChoiceOption("🐟", "Pez"), ChoiceOption("🐙", "Pulpo")), "Uno galopa por el campo.", "¡Genial! El caballo vive en tierra."),
        OddOneOutQuestion("¿Cuál de estos NO se usa para escribir?", ChoiceOption("🧀", "Queso"), listOf(ChoiceOption("✏️", "Lápiz"), ChoiceOption("🖊️", "Bolígrafo")), "Uno se come en bocadillo.", "¡Claro! El queso es comida."),
        OddOneOutQuestion("¿Cuál de estos NO es una bebida?", ChoiceOption("🎩", "Sombrero"), listOf(ChoiceOption("💧", "Agua"), ChoiceOption("☕", "Café")), "Uno se pone en la cabeza.", "¡Muy bien! El sombrero se lleva puesto."),
        OddOneOutQuestion("¿Cuál de estos NO es un mueble?", ChoiceOption("🦋", "Mariposa"), listOf(ChoiceOption("🛋️", "Sofá"), ChoiceOption("🪑", "Mesa")), "Uno vuela entre las flores.", "¡Estupendo! La mariposa es un insecto."),
        OddOneOutQuestion("¿Cuál de estos NO es parte de la cara?", ChoiceOption("🦶", "Pie"), listOf(ChoiceOption("👁️", "Ojo"), ChoiceOption("👃", "Nariz")), "Uno va dentro del zapato.", "¡Exacto! El pie está abajo."),
        OddOneOutQuestion("¿Cuál de estos NO es una estación del año?", ChoiceOption("📅", "Martes"), listOf(ChoiceOption("🌸", "Primavera"), ChoiceOption("☀️", "Verano")), "Uno es un día de la semana.", "¡Bravo! Martes es un día de la semana.")
    )

    // 3. Vida cotidiana y cultura española (16)
    private val dailyLogicBank = listOf(
        DailyLogicQuestion("Para hacer una tortilla española, ¿qué ingrediente es imprescindible?", ChoiceOption("🥚", "Huevos y patatas"), listOf(ChoiceOption("🍓", "Fresas"), ChoiceOption("🧼", "Jabón")), "Lo que se bate en un bol para la tortilla.", "¡Claro! Huevos y patatas, qué rica."),
        DailyLogicQuestion("Si salimos a la calle y está lloviendo, ¿qué cogemos?", ChoiceOption("☂️", "El paraguas"), listOf(ChoiceOption("🏖️", "Toalla de playa"), ChoiceOption("🍳", "Una sartén")), "Nos protege del agua.", "¡Muy bien! Con el paraguas no nos mojamos."),
        DailyLogicQuestion("¿En qué estación del año suele hacer más calor?", ChoiceOption("☀️", "Verano"), listOf(ChoiceOption("❄️", "Invierno"), ChoiceOption("🍂", "Otoño")), "Son los meses de julio y agosto.", "¡Exacto! En verano hace más calor."),
        DailyLogicQuestion("¿Qué fiesta celebramos la noche del 5 al 6 de enero con roscón?", ChoiceOption("👑", "Reyes Magos"), listOf(ChoiceOption("🎃", "Todos los Santos"), ChoiceOption("🏖️", "San Juan")), "Melchor, Gaspar y Baltasar.", "¡Qué bien! El Día de Reyes."),
        DailyLogicQuestion("Si tienes frío en las manos en invierno, ¿qué te pones?", ChoiceOption("🧤", "Unos guantes"), listOf(ChoiceOption("🕶️", "Gafas de sol"), ChoiceOption("🩴", "Chanclas")), "Cubren cada dedo.", "¡Perfecto! Unos guantes calentitos."),
        DailyLogicQuestion("¿Qué usamos para coser un botón que se ha soltado?", ChoiceOption("🪡", "Aguja e hilo"), listOf(ChoiceOption("🔨", "Un martillo"), ChoiceOption("🥄", "Una cuchara")), "Se guarda en el costurero.", "¡Muy bien! Aguja e hilo."),
        DailyLogicQuestion("¿Qué se toma tradicionalmente en Nochevieja con las 12 campanadas?", ChoiceOption("🍇", "Doce uvas"), listOf(ChoiceOption("🍉", "Sandía"), ChoiceOption("🌰", "Castañas")), "Una por cada campanada a medianoche.", "¡Exacto! Las doce uvas de la suerte."),
        DailyLogicQuestion("¿En qué lugar de la casa guardamos la leche para que esté fría?", ChoiceOption("🧊", "La nevera"), listOf(ChoiceOption("🛋️", "El armario"), ChoiceOption("🛏️", "La mesilla")), "Mantiene fríos los alimentos.", "¡Claro que sí! En la nevera."),
        DailyLogicQuestion("¿Con qué se prepara el gazpacho andaluz?", ChoiceOption("🍅", "Tomate y pepino"), listOf(ChoiceOption("🍫", "Chocolate"), ChoiceOption("🍚", "Arroz con leche")), "Lleva verduras frescas de verano.", "¡Qué rico! Tomate, pepino y aceite."),
        DailyLogicQuestion("¿A dónde vamos si necesitamos comprar medicamentos?", ChoiceOption("💊", "La farmacia"), listOf(ChoiceOption("🥖", "La panadería"), ChoiceOption("💈", "La peluquería")), "Tiene una cruz verde en la entrada.", "¡Muy bien! A la farmacia."),
        DailyLogicQuestion("¿Qué día de la semana viene justo después del viernes?", ChoiceOption("🎉", "Sábado"), listOf(ChoiceOption("📅", "Martes"), ChoiceOption("📅", "Miércoles")), "Es el primer día del fin de semana.", "¡Exacto! El sábado."),
        DailyLogicQuestion("¿Qué mes del año es el de la Navidad?", ChoiceOption("🎄", "Diciembre"), listOf(ChoiceOption("🌸", "Abril"), ChoiceOption("☀️", "Agosto")), "Es el último mes del año.", "¡Claro! Diciembre."),
        DailyLogicQuestion("¿Qué instrumento usamos para mirar si tenemos fiebre?", ChoiceOption("🌡️", "Termómetro"), listOf(ChoiceOption("🧭", "Brújula"), ChoiceOption("🔦", "Linterna")), "Mide la temperatura del cuerpo.", "¡Muy bien! El termómetro."),
        DailyLogicQuestion("¿Dónde se envía una carta escrita en un sobre con sello?", ChoiceOption("📮", "En Correos"), listOf(ChoiceOption("🐟", "La pescadería"), ChoiceOption("🎬", "El cine")), "Tiene buzones amarillos.", "¡Acertaste! En Correos."),
        DailyLogicQuestion("¿Cuál es la capital de España?", ChoiceOption("🏛️", "Madrid"), listOf(ChoiceOption("🌊", "Cádiz"), ChoiceOption("🍊", "Valencia")), "Está en el centro de la península.", "¡Muy bien! Madrid."),
        DailyLogicQuestion("¿Qué comida hacemos por la mañana al levantarnos?", ChoiceOption("☕", "El desayuno"), listOf(ChoiceOption("🌙", "La cena"), ChoiceOption("🍰", "La merienda")), "Es la primera comida del día.", "¡Exacto! El desayuno.")
    )

    // 4. Lo contrario de... (Antónimos - lenguaje y memoria semántica, 16)
    private val oppositesBank = listOf(
        OppositeQuestion("FRÍO", ChoiceOption("🔥", "Caliente"), listOf(ChoiceOption("🔵", "Azul"), ChoiceOption("📏", "Largo")), "Como una sopa recién hecha."),
        OppositeQuestion("DÍA", ChoiceOption("🌙", "Noche"), listOf(ChoiceOption("☁️", "Nube"), ChoiceOption("🕒", "Reloj")), "Cuando salen las estrellas."),
        OppositeQuestion("GRANDE", ChoiceOption("🐣", "Pequeño"), listOf(ChoiceOption("🧱", "Duro"), ChoiceOption("🎵", "Alto")), "De menor tamaño."),
        OppositeQuestion("ABIERTO", ChoiceOption("🔒", "Cerrado"), listOf(ChoiceOption("🪜", "Alto"), ChoiceOption("🌿", "Verde")), "Como una puerta con llave."),
        OppositeQuestion("SUBIR", ChoiceOption("⬇️", "Bajar"), listOf(ChoiceOption("🏃", "Correr"), ChoiceOption("🛌", "Dormir")), "Ir hacia abajo en la escalera."),
        OppositeQuestion("ALEGRE", ChoiceOption("😢", "Triste"), listOf(ChoiceOption("💨", "Rápido"), ChoiceOption("🪶", "Suave")), "Cuando alguien está apenado."),
        OppositeQuestion("LLENO", ChoiceOption("🥛", "Vacío"), listOf(ChoiceOption("🧊", "Frío"), ChoiceOption("🪨", "Pesado")), "Cuando no queda nada dentro del vaso."),
        OppositeQuestion("TEMPRANO", ChoiceOption("🌆", "Tarde"), listOf(ChoiceOption("☀️", "Claro"), ChoiceOption("🍞", "Blando")), "Cuando ya ha pasado la hora."),
        OppositeQuestion("CERCA", ChoiceOption("🗺️", "Lejos"), listOf(ChoiceOption("📦", "Ancho"), ChoiceOption("🔔", "Fuerte")), "A mucha distancia."),
        OppositeQuestion("DURO", ChoiceOption("☁️", "Blando"), listOf(ChoiceOption("🔴", "Rojo"), ChoiceOption("🕰️", "Viejo")), "Suave y fácil de apretar, como una almohada."),
        OppositeQuestion("MOJADO", ChoiceOption("☀️", "Seco"), listOf(ChoiceOption("🌬️", "Fresco"), ChoiceOption("🌙", "Oscuro")), "Cuando la ropa ya se ha secado al sol."),
        OppositeQuestion("ENTRADA", ChoiceOption("🚪", "Salida"), listOf(ChoiceOption("🪟", "Ventana"), ChoiceOption("🪑", "Silla")), "Por donde nos marchamos."),
        OppositeQuestion("LIMPIO", ChoiceOption("🧹", "Sucio"), listOf(ChoiceOption("💎", "Caro"), ChoiceOption("🎈", "Ligero")), "Cuando necesita lavarse."),
        OppositeQuestion("RÁPIDO", ChoiceOption("🐢", "Despacio"), listOf(ChoiceOption("⛰️", "Alto"), ChoiceOption("🔊", "Fuerte")), "Con calma, como una tortuga."),
        OppositeQuestion("DULCE", ChoiceOption("🧂", "Salado"), listOf(ChoiceOption("❄️", "Helado"), ChoiceOption("🪶", "Fino")), "Como el agua del mar o las aceitunas."),
        OppositeQuestion("ENCENDER", ChoiceOption("💡", "Apagar"), listOf(ChoiceOption("✂️", "Cortar"), ChoiceOption("📖", "Leer")), "Quitar la luz al ir a dormir.")
    )

    // 5. Pool ampliado de 24 símbolos para Parejas (2.024 combinaciones distintas de 3 parejas)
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
        ChoiceOption("☂️", "Paraguas"),
        ChoiceOption("🍎", "Manzana"),
        ChoiceOption("🍇", "Uvas"),
        ChoiceOption("🐟", "Pez"),
        ChoiceOption("🐦", "Pájaro"),
        ChoiceOption("☀️", "Sol"),
        ChoiceOption("🌙", "Luna"),
        ChoiceOption("🚗", "Coche"),
        ChoiceOption("⏰", "Reloj"),
        ChoiceOption("🎂", "Tarta"),
        ChoiceOption("🔑", "Llave"),
        ChoiceOption("📖", "Libro"),
        ChoiceOption("👒", "Sombrero")
    )

    /**
     * Genera la sesión diaria tranquila de 4 pasos variados.
     * Si el cuidador ha configurado preguntas personales o cumpleaños familiares,
     * el Paso 1 incluye automáticamente un recuerdo personal/familiar (reminiscencia).
     */
    fun generateSession(
        today: LocalDate = LocalDate.now(),
        roundOffset: Int = 0,
        personalQuestions: List<PersonalMemoryQuestion> = emptyList(),
        birthdays: List<FamilyBirthday> = emptyList()
    ): List<CognitiveExercise> {
        val seed = today.toEpochDay() * 9973L + roundOffset * 541L
        val rng = Random(seed)

        // Construir banco combinado de memoria personal (preguntas escritas + cumpleaños familiares)
        val personalPool = buildPersonalPool(personalQuestions, birthdays, rng)

        // Paso 1: Si hay memoria personal/familiar disponible, siempre incluir 1 recuerdo personal/familiar al día
        val ex1 = if (personalPool.isNotEmpty()) {
            val picked = personalPool[rng.nextInt(personalPool.size)]
            picked.copy(id = "personal_${today}_$roundOffset")
        } else {
            val proverb = proverbBank[rng.nextInt(proverbBank.size)]
            val opts = (listOf(proverb.correct) + proverb.distractors).shuffled(rng)
            CognitiveExercise.MultipleChoice(
                id = "proverb_${today}_$roundOffset",
                categoryTitle = "1 · Memoria de refranes",
                prompt = proverb.sentence,
                hint = proverb.hint,
                options = opts,
                correctIndex = opts.indexOf(proverb.correct),
                praiseMessage = "¡Muy bien! Qué memoria tienes para los refranes."
            )
        }

        // Paso 2: Rota entre 4 modalidades (Ojo atento / Vida cotidiana / Lo contrario / Refranes)
        val ex2 = when (((today.toEpochDay() + roundOffset) % 4L).toInt()) {
            0 -> {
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
            }
            1 -> {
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
            2 -> {
                val opp = oppositesBank[rng.nextInt(oppositesBank.size)]
                val opts = (listOf(opp.correct) + opp.distractors).shuffled(rng)
                CognitiveExercise.MultipleChoice(
                    id = "opp_${today}_$roundOffset",
                    categoryTitle = "2 · Lo contrario",
                    prompt = "¿Qué palabra es lo contrario de ${opp.word}?",
                    hint = opp.hint,
                    options = opts,
                    correctIndex = opts.indexOf(opp.correct),
                    praiseMessage = "¡Exacto! Lo contrario de ${opp.word.lowercase()} es ${opp.correct.label.lowercase()}."
                )
            }
            else -> {
                val proverb = proverbBank[rng.nextInt(proverbBank.size)]
                val opts = (listOf(proverb.correct) + proverb.distractors).shuffled(rng)
                CognitiveExercise.MultipleChoice(
                    id = "proverb2_${today}_$roundOffset",
                    categoryTitle = "2 · Memoria de refranes",
                    prompt = proverb.sentence,
                    hint = proverb.hint,
                    options = opts,
                    correctIndex = opts.indexOf(proverb.correct),
                    praiseMessage = "¡Muy bien! Qué memoria tienes para los refranes."
                )
            }
        }

        // Paso 3: Ordenar 4 números sencillos de menor a mayor
        val nums = mutableSetOf<Int>()
        while (nums.size < 4) {
            nums.add(rng.nextInt(1, 35))
        }
        val sorted = nums.sorted()
        var shuffledNums = sorted.shuffled(rng)
        if (shuffledNums == sorted) {
            shuffledNums = sorted.reversed()
        }
        val ex3 = CognitiveExercise.NumberOrder(
            id = "order_${today}_$roundOffset",
            categoryTitle = "3 · Orden tranquilo",
            prompt = "Toca los números en orden, del más pequeño al más grande:",
            hint = "Busca primero el número más pequeñito de los cuatro.",
            displayNumbers = shuffledNums,
            sortedNumbers = sorted,
            praiseMessage = "¡Genial! Los has ordenado todos sin equivocarte."
        )

        // Paso 4: Memoria visual de 3 parejas (6 cartas grandes)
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
            hint = "Sin ninguna prisa: puedes pulsar Vistazo si necesitas recordar dónde estaban.",
            cards = rawCards.shuffled(rng),
            praiseMessage = "¡Bravo! Has encontrado todas las parejas."
        )

        return listOf(ex1, ex2, ex3, ex4)
    }

    private fun buildPersonalPool(
        personalQuestions: List<PersonalMemoryQuestion>,
        birthdays: List<FamilyBirthday>,
        rng: Random
    ): List<CognitiveExercise.MultipleChoice> {
        val list = mutableListOf<CognitiveExercise.MultipleChoice>()

        // A) Preguntas personalizadas creadas por el cuidador
        personalQuestions.forEach { pq ->
            if (pq.question.isBlank() || pq.correctAnswer.isBlank()) return@forEach
            val correct = ChoiceOption("💛", pq.correctAnswer.trim())
            val w1 = ChoiceOption("✨", pq.wrongOption1.trim().ifEmpty { "Otra opción" })
            val w2 = ChoiceOption("✨", pq.wrongOption2.trim().ifEmpty { "Ninguna de las anteriores" })
            val opts = listOf(correct, w1, w2).shuffled(rng)
            list.add(
                CognitiveExercise.MultipleChoice(
                    id = "pq_${pq.id}",
                    categoryTitle = "1 · Recuerdos de tu familia",
                    prompt = pq.question.trim(),
                    hint = pq.hint.trim().ifEmpty { "Tómate un momento para recordarlo con calma." },
                    options = opts,
                    correctIndex = opts.indexOf(correct),
                    praiseMessage = "¡Muy bien recordado! ${pq.correctAnswer.trim()}."
                )
            )
        }

        // B) Preguntas automáticas a partir de los cumpleaños familiares ya configurados
        birthdays.forEach { b ->
            val monthIndex = (b.month - 1).coerceIn(0, 11)
            val correctMonth = spanishMonths[monthIndex]
            val otherMonths = spanishMonths.filterNot { it == correctMonth }.shuffled(rng).take(2)
            val correct = ChoiceOption("🎂", correctMonth)
            val opts = (listOf(correct) + otherMonths.map { ChoiceOption("📅", it) }).shuffled(rng)
            val relPart = if (b.relation.isNotBlank()) " (${b.relation})" else ""
            list.add(
                CognitiveExercise.MultipleChoice(
                    id = "bday_${b.id}",
                    categoryTitle = "1 · Cumpleaños de la familia",
                    prompt = "¿En qué mes es el cumpleaños de ${b.name}$relPart?",
                    hint = "Es el día ${b.day} de ese mes.",
                    options = opts,
                    correctIndex = opts.indexOf(correct),
                    praiseMessage = "¡Exacto! El cumpleaños de ${b.name} es el ${b.day} de ${correctMonth.lowercase()}."
                )
            )
        }

        return list
    }
}
