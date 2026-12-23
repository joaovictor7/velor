package app.velor.feature.login.presentation.ui.signuppassword.viewmodel

internal sealed interface SignUpPasswordError {
    data object EmailAlreadyInUse : SignUpPasswordError
    data object WeakPassword : SignUpPasswordError
}
