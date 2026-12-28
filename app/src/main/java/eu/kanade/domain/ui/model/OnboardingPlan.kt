package eu.kanade.domain.ui.model

enum class OnboardingStepKind { CONTENT_TYPES, SOURCES, THEME, STORAGE, PERMISSION, GUIDES }

/** The wizard's steps. The sources step is left out when there is nothing to suggest for the ticked types. */
fun onboardingPlan(hasSources: Boolean): List<OnboardingStepKind> =
    OnboardingStepKind.entries.filter { hasSources || it != OnboardingStepKind.SOURCES }
