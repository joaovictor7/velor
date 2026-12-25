package app.velor.core.auth.data.session

import kotlinx.coroutines.flow.Flow

internal class UnsentChanges(val count: Flow<Int>)
