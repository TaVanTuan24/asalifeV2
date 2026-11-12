package io.github.tavantuan24.asalife.app

internal fun rememberedPlannerSection(raw: String?): String =
    if (raw == PlannerSection.Alarms.name) PlannerSection.Alarms.name else PlannerSection.Schedule.name

internal fun rememberedScheduleView(raw: String?): String = if (raw == "Week") "Week" else "Day"
