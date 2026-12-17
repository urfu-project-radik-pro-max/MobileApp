package com.example.mobilereader.ui.settings

internal enum class ProfileEntryOrigin {
    LIBRARY,
    READER,
}

internal enum class ProfileFlowScreen {
    SETTINGS,
    SIGN_IN,
}

internal data class ProfileFlowState(
    val origin: ProfileEntryOrigin,
    val screen: ProfileFlowScreen,
)

internal fun openProfileSettings(origin: ProfileEntryOrigin): ProfileFlowState =
    ProfileFlowState(origin = origin, screen = ProfileFlowScreen.SETTINGS)

internal fun ProfileFlowState.openSignIn(): ProfileFlowState =
    copy(screen = ProfileFlowScreen.SIGN_IN)

internal fun ProfileFlowState.handleBack(): ProfileFlowState? =
    when (screen) {
        ProfileFlowScreen.SIGN_IN -> copy(screen = ProfileFlowScreen.SETTINGS)
        ProfileFlowScreen.SETTINGS -> null
    }

internal fun restoreProfileFlowState(
    originName: String?,
    screenName: String?,
): ProfileFlowState? {
    val origin = originName
        ?.let { name -> ProfileEntryOrigin.entries.firstOrNull { it.name == name } }
        ?: return null
    val screen = screenName
        ?.let { name -> ProfileFlowScreen.entries.firstOrNull { it.name == name } }
        ?: return null
    return ProfileFlowState(origin = origin, screen = screen)
}
