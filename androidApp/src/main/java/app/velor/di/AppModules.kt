package app.velor.di

import app.velor.shared.di.platformModules
import app.velor.shared.di.sharedModules

internal val appModules = sharedModules + platformModules + appModule
