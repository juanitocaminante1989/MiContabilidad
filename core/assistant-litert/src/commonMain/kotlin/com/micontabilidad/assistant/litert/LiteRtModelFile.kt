package com.micontabilidad.assistant.litert

/**
 * Archivo de modelo `.litertlm` que se descarga bajo demanda. La URL apunta a una revisión fija
 * del repositorio para que el tamaño y el hash no cambien.
 */
data class LiteRtModelFile(
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String,
) {
    companion object {
        /** Gemma 4 E2B instruido (Apache-2.0), formato LiteRT-LM genérico (CPU y GPU). */
        val GEMMA_4_E2B = LiteRtModelFile(
            fileName = "gemma-4-E2B-it.litertlm",
            url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/" +
                "2e12bfd869b2962984f97a1f2a26807316d534cc/gemma-4-E2B-it.litertlm",
            sizeBytes = 2_588_147_712L,
            sha256 = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c",
        )
    }
}
