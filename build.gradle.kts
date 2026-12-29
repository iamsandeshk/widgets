plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// Widgetzy has its own design system. Dropping Material from every classpath makes any
// Material import a compile error rather than a review comment.
subprojects {
    configurations.configureEach {
        exclude(group = "androidx.compose.material")
        exclude(group = "androidx.compose.material3")
        exclude(group = "com.google.android.material")
    }
}
