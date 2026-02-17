package com.example.himnario

import android.app.Application

class HimnarioApp : Application() {
    val database: HimnoDatabase by lazy { HimnoDatabase.getDatabase(this) }
}