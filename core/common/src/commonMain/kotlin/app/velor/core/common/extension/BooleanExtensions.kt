package app.velor.core.common.extension

val Boolean?.orTrue get() = this != false
val Boolean?.orFalse get() = this == true