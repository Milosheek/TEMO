package com.example.skupsie
import android.app.Application
import com.example.skupsie.data.AppDependencies
class SkupSieApplication : Application() {
    val dependencies by lazy { AppDependencies(this) }
}
