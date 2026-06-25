package com.example.spatial
import com.meta.spatial.runtime.Scene
import java.lang.reflect.Method

fun printSceneMethods(scene: Scene) {
    scene.javaClass.methods.forEach { println(it.name) }
}
