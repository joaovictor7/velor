package modularization

import enums.Flavor
import org.gradle.api.Project
import org.gradle.api.provider.Provider

internal fun Project.webFirebaseApiKey(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP -> optionalProperty("velor.firebase.web.apiKey", "VELOR_FIREBASE_WEB_API_KEY")
    Flavor.PRODUCTION -> optionalProperty("velor.firebase.web.apiKey.prod", "VELOR_FIREBASE_WEB_API_KEY_PROD")
}

internal fun Project.webFirebaseApplicationId(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP -> optionalProperty("velor.firebase.web.applicationId", "VELOR_FIREBASE_WEB_APPLICATION_ID")
    Flavor.PRODUCTION ->
        optionalProperty("velor.firebase.web.applicationId.prod", "VELOR_FIREBASE_WEB_APPLICATION_ID_PROD")
}

internal fun Project.webFirebaseProjectId(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP -> optionalProperty("velor.firebase.web.projectId", "VELOR_FIREBASE_WEB_PROJECT_ID")
    Flavor.PRODUCTION -> optionalProperty("velor.firebase.web.projectId.prod", "VELOR_FIREBASE_WEB_PROJECT_ID_PROD")
}

internal fun Project.webFirebaseMeasurementId(flavor: Flavor): Provider<String> = when (flavor) {
    Flavor.DEVELOP -> optionalProperty("velor.firebase.web.measurementId", "VELOR_FIREBASE_WEB_MEASUREMENT_ID")
    Flavor.PRODUCTION ->
        optionalProperty("velor.firebase.web.measurementId.prod", "VELOR_FIREBASE_WEB_MEASUREMENT_ID_PROD")
}
