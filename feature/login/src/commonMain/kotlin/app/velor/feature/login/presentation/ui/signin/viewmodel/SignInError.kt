package app.velor.feature.login.presentation.ui.signin.viewmodel

internal sealed interface SignInError {
    data object InvalidCredentials : SignInError
}
