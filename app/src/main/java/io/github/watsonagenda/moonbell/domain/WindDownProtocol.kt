package io.github.watsonagenda.moonbell.domain

import io.github.watsonagenda.moonbell.R
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * The default wind-down protocol: 12 steps timed backwards from lights-out,
 * built from sleep-medicine evidence and graded honestly by strength.
 * Every step carries a citation label; the full reference list is in docs/SCIENCE.md.
 */
object WindDownProtocol {

    /** The caffeine cutoff plus the T-90 to T ladder. */
    val liteKeys: Set<String> = setOf(
        "caffeine_cutoff",
        "work_shutdown",
        "phone_away",
        "paper_book",
        "lights_out",
    )

    const val LADDER_START_MINUTES: Long = 90L

    fun ladderCopy(bedtime: LocalTime): String =
        DateTimeFormatter.ofPattern("HH:mm").format(bedtime.minusMinutes(LADDER_START_MINUTES))

    val steps: List<RitualStepSpec> = listOf(
        RitualStepSpec(
            key = "caffeine_cutoff",
            kind = RitualStepKind.CUTOFF,
            offsetMinutes = -480,
            titleRes = R.string.step_caffeine_cutoff_title,
            bodyRes = R.string.step_caffeine_cutoff_body,
            icon = StepIcon.COFFEE,
            strength = EvidenceStrength.STRONG,
            citationLabel = "Drake et al., 2013",
        ),
        RitualStepSpec(
            key = "alcohol_cutoff",
            kind = RitualStepKind.CUTOFF,
            offsetMinutes = -240,
            titleRes = R.string.step_alcohol_cutoff_title,
            bodyRes = R.string.step_alcohol_cutoff_body,
            icon = StepIcon.WINE,
            strength = EvidenceStrength.MODERATE,
            citationLabel = "Ebrahim et al., 2013",
        ),
        RitualStepSpec(
            key = "dinner",
            offsetMinutes = -180,
            titleRes = R.string.step_dinner_title,
            bodyRes = R.string.step_dinner_body,
            icon = StepIcon.DINNER,
            strength = EvidenceStrength.WEAK,
            citationLabel = "Crispim et al., 2011",
        ),
        RitualStepSpec(
            key = "exercise_cutoff",
            kind = RitualStepKind.CUTOFF,
            offsetMinutes = -150,
            titleRes = R.string.step_exercise_cutoff_title,
            bodyRes = R.string.step_exercise_cutoff_body,
            icon = StepIcon.DUMBBELL,
            strength = EvidenceStrength.WEAK,
            citationLabel = "Stutz et al., 2019",
        ),
        RitualStepSpec(
            key = "dim_lights",
            offsetMinutes = -120,
            titleRes = R.string.step_dim_lights_title,
            bodyRes = R.string.step_dim_lights_body,
            icon = StepIcon.LIGHT,
            strength = EvidenceStrength.MODERATE,
            citationLabel = "Chang et al., 2015",
        ),
        RitualStepSpec(
            key = "work_shutdown",
            offsetMinutes = -90,
            titleRes = R.string.step_work_shutdown_title,
            bodyRes = R.string.step_work_shutdown_body,
            icon = StepIcon.LAPTOP,
            strength = EvidenceStrength.WEAK,
            citationLabel = "Irish et al., 2015",
        ),
        RitualStepSpec(
            key = "warm_shower",
            offsetMinutes = -75,
            titleRes = R.string.step_warm_shower_title,
            bodyRes = R.string.step_warm_shower_body,
            icon = StepIcon.BATH,
            strength = EvidenceStrength.MODERATE,
            citationLabel = "Haghayegh et al., 2019",
        ),
        RitualStepSpec(
            key = "phone_away",
            offsetMinutes = -60,
            titleRes = R.string.step_phone_away_title,
            bodyRes = R.string.step_phone_away_body,
            icon = StepIcon.PHONE,
            strength = EvidenceStrength.MODERATE,
            citationLabel = "Exelmans & Van den Bulck, 2016",
        ),
        RitualStepSpec(
            key = "bedroom_mode",
            offsetMinutes = -45,
            titleRes = R.string.step_bedroom_mode_title,
            bodyRes = R.string.step_bedroom_mode_body,
            icon = StepIcon.BED,
            strength = EvidenceStrength.WEAK,
            citationLabel = "Irish et al., 2015",
        ),
        RitualStepSpec(
            key = "brain_dump",
            offsetMinutes = -30,
            titleRes = R.string.step_brain_dump_title,
            bodyRes = R.string.step_brain_dump_body,
            icon = StepIcon.BRAIN,
            strength = EvidenceStrength.MODERATE,
            citationLabel = "Scullin et al., 2018",
        ),
        RitualStepSpec(
            key = "paper_book",
            offsetMinutes = -15,
            titleRes = R.string.step_paper_book_title,
            bodyRes = R.string.step_paper_book_body,
            icon = StepIcon.BOOK,
            strength = EvidenceStrength.MODERATE,
            citationLabel = "Chang et al., 2015",
        ),
        RitualStepSpec(
            key = "lights_out",
            offsetMinutes = 0,
            titleRes = R.string.step_lights_out_title,
            bodyRes = R.string.step_lights_out_body,
            icon = StepIcon.MOON,
            strength = EvidenceStrength.STRONG,
            citationLabel = "Watson et al., 2015",
            defaultEnabled = true,
        ),
    )

    fun spec(key: String): RitualStepSpec? = steps.firstOrNull { it.key == key }

    fun defaultDisabledKeys(enabledKeys: Set<String> = liteKeys): Set<String> =
        steps.filter { it.key !in enabledKeys }.map { it.key }.toSet()

    fun enabledKeys(disabledKeys: Set<String>): Set<String> =
        steps.filter { it.key !in disabledKeys }.map { it.key }.toSet()
}
