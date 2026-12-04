package com.example.game.ui

import android.content.Context
import android.opengl.GLSurfaceView
import com.example.game.engine.GameSimulation
import com.example.game.engine.HorrorRenderer

class HorrorGLSurfaceView(
    context: Context,
    simulation: GameSimulation
) : GLSurfaceView(context) {

    init {
        setEGLContextClientVersion(2)
        setRenderer(HorrorRenderer(simulation))
        renderMode = RENDERMODE_CONTINUOUSLY
    }
}
