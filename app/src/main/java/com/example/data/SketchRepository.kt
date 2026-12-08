package com.example.data

import com.example.engine.CppGenerator
import com.example.model.SketchProgram
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SketchRepository(private val dao: SketchDao) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(SketchProgram::class.java)

    val sketches: Flow<List<SketchProgram>> = dao.observeAll().map { entities ->
        entities.mapNotNull { entity ->
            runCatching { adapter.fromJson(entity.programJson) }.getOrNull()
        }
    }

    suspend fun saveSketch(program: SketchProgram) {
        val updated = program.copy(updatedAt = System.currentTimeMillis())
        val json = adapter.toJson(updated)
        val count = CppGenerator.collectAllBlocks(updated).size
        dao.upsert(
            SketchEntity(
                id = updated.id,
                name = updated.name,
                boardName = updated.boardName,
                programJson = json,
                blockCount = count,
                updatedAt = updated.updatedAt,
            )
        )
    }

    suspend fun deleteSketch(id: String) {
        dao.deleteById(id)
    }

    fun exportJson(program: SketchProgram): String {
        return adapter.indent("  ").toJson(program)
    }

    fun importJson(raw: String): SketchProgram? {
        return runCatching { adapter.fromJson(raw) }.getOrNull()
    }
}
