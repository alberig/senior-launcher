package com.seniorlauncher.midia.domain

import com.seniorlauncher.midia.data.model.DailyProverb
import java.time.LocalDate

/**
 * Refrán popular del día (con toque interactivo suave: adivinar cómo termina).
 */
object DailyProverbProvider {

    private val proverbs = listOf(
        DailyProverb("Al mal tiempo,", "buena cara.", "Afrontar las dificultades siempre con optimismo."),
        DailyProverb("A quien madruga,", "Dios le ayuda.", "Empezar el día con energía trae buenos frutos."),
        DailyProverb("No hay mal", "que por bien no venga.", "Incluso de lo menos bueno puede salir algo positivo."),
        DailyProverb("En abril,", "aguas mil.", "La primavera trae lluvias que renuevan el campo."),
        DailyProverb("Hasta el cuarenta de mayo,", "no te quites el sayo.", "En primavera aún puede refrescar por las tardes."),
        DailyProverb("Más vale tarde", "que nunca.", "Siempre estamos a tiempo de hacer algo bueno."),
        DailyProverb("Quien tiene un amigo,", "tiene un tesoro.", "La amistad verdadera no tiene precio."),
        DailyProverb("Barriga llena,", "corazón contento.", "Una buena comida siempre alegra el ánimo."),
        DailyProverb("Despacio y buena letra,", "que el hacer las cosas bien importa más que hacerlas.", "Sin prisas todo sale mucho mejor."),
        DailyProverb("No por mucho madrugar", "amanece más temprano.", "Cada cosa tiene su momento y su ritmo."),
        DailyProverb("A caballo regalado,", "no le mires el diente.", "Los detalles recibidos con cariño siempre se agradecen."),
        DailyProverb("Agua que no has de beber,", "déjala correr.", "Mejor no preocuparse por lo que no nos corresponde."),
        DailyProverb("El que la sigue,", "la consigue.", "Con paciencia y constancia se logran las cosas."),
        DailyProverb("Más vale maña", "que fuerza.", "La experiencia y la calma valen más que el apuro."),
        DailyProverb("Donde hay confianza,", "da gusto estar.", "El cariño familiar hace cualquier lugar un hogar."),
        DailyProverb("Cada maestrillo", "tiene su librillo.", "Cada persona tiene su propia manera sabia de hacer las cosas."),
        DailyProverb("Año de nieves,", "año de bienes.", "El invierno frío suele traer buenas cosechas."),
        DailyProverb("A palabras necias,", "oídos sordos.", "No hacer caso a lo que no aporta paz."),
        DailyProverb("Obras son amores,", "y no buenas razones.", "El cariño se demuestra en los pequeños gestos diarios."),
        DailyProverb("Lo bueno, si breve,", "dos veces bueno.", "Lo sencillo y claro se disfruta mucho más."),
        DailyProverb("Quien canta,", "su mal espanta.", "La música alegra el corazón y quita las penas."),
        DailyProverb("En casa del herrero,", "cuchillo de palo.", "A veces cuidamos más lo de fuera que lo propio."),
        DailyProverb("Más vale pájaro en mano", "que ciento volando.", "Valorar lo bonito que ya tenemos hoy."),
        DailyProverb("No dejes para mañana", "lo que puedas hacer hoy.", "Aprovechar el momento con tranquilidad."),
        DailyProverb("De tal palo,", "tal astilla.", "Los hijos y nietos heredan lo mejor de su familia."),
        DailyProverb("Cuando el río suena,", "agua lleva.", "Las señales pequeñas suelen anunciar novedades."),
        DailyProverb("Zapatero,", "a tus zapatos.", "Cada cual brilla en lo que mejor sabe hacer."),
        DailyProverb("A buen entendedor,", "pocas palabras bastan.", "Con quienes nos quieren sobran las explicaciones."),
        DailyProverb("Haz el bien", "y no mires a quién.", "Ayudar siempre vuelve multiplicado en alegría."),
        DailyProverb("Tras la tempestad,", "siempre llega la calma.", "Los días tranquilos y soleados siempre regresan.")
    )

    fun getTodayProverb(today: LocalDate = LocalDate.now()): DailyProverb {
        val index = ((today.toEpochDay() % proverbs.size) + proverbs.size).toInt() % proverbs.size
        return proverbs[index]
    }
}
