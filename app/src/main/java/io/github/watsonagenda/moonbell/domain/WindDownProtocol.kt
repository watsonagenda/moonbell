package io.github.watsonagenda.moonbell.domain

import io.github.watsonagenda.moonbell.R

/**
 * The default wind-down protocol. Offsets are minutes relative to lights-out.
 * Every step carries a citation label so the UI can show the evidence honestly.
 * The full reference list lives in docs/SCIENCE.md.
 */
object WindDownProtocol {

    val steps: List<RitualStepSpec> = listOf(
        RitualStepSpec(
            key = "caffeine_cutoff",
            offsetMinutes = -480,
            titleRes = R.string.step_caffeine_cutoff_title,
            bodyRes = R.string.step_caffeine_cutoff_body,
            icon = StepIcon.COFFEE,
            strength = EvidenceStrength.STRONG,
            citationLabel = "Drake et al., 2013",
        ),
        RitualStepSpec(
            key = "exercise_cutoff",
            offsetMinutes = -240,
            titleRes = R.string.step_exercise_cutoff_title,
            bodyRes = R.string.step_exercise_cutoff_body,
            icon = StepIcon.DUMBBELL,
            strength = EvidenceStrength.WEAK,
            citationLabel = "Kline et al., 2012",
        ),
        RitualStepSpec(
            key = "dinner_drinks",
            offsetMinutes = -180,
            titleRes = R.string.step_dinner_drinks_title,
            bodyRes = R.string.step_dinner_drinks_body,
            icon = StepIcon.DINNER,
            strength = EvidenceStrength.MODERATE,
            citationLabel = "Ebrahim et al., 2013",
        ),
        RitualStepSpec(
            key = "dim_lights",
            offsetMinutes = -120,
            titleRes = R.string.step_dim_lights_title,
            bodyRes = R.string.step_dim_lights_body,
            icon = StepIcon.LIGHT,
            strength = EvidenceStrength.STRONG,
            citationLabel = "Chang et al., 2015",
        ),
        RitualStepSpec(
            key = "brain_dump",
            offsetMinutes = -90,
            titleRes = R.string.step_brain_dump_title,
            bodyRes = R.string.step_brain_dump_body,
            icon = StepIcon.BRAIN,
            strength = EvidenceStrength.STRONG,
            citationLabel = "Scullin et al., 2018",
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
            offsetMinutes = -30,
            titleRes = R.string.step_phone_away_title,
            bodyRes = R.string.step_phone_away_body,
            icon = StepIcon.PHONE,
            strength = EvidenceStrength.MODERATE,
            citationLabel = "Walker, 2017",
        ),
        RitualStepSpec(
            key = "bed_prep",
            offsetMinutes = -15,
            titleRes = R.string.step_bed_prep_title,
            bodyRes = R.string.step_bed_prep_body,
            icon = StepIcon.BED,
            strength = EvidenceStrength.RITUAL,
            citationLabel = "Irish et al., 2015",
        ),
        RitualStepSpec(
            key = "lights_out",
            offsetMinutes = 0,
            titleRes = R.string.step_lights_out_title,
            bodyRes = R.string.step_lights_out_body,
            icon = StepIcon.MOON,
            strength = EvidenceStrength.RITUAL,
            citationLabel = "Borbély, 1982",
            defaultEnabled = true,
        ),
    )

    fun spec(key: String): RitualStepSpec? = steps.firstOrNull { it.key == key }

    fun enabledKeys(disabledKeys: Set<String>): Set<String> =
        steps.filter { it.key !in disabledKeys }.map { it.key }.toSet()
}
