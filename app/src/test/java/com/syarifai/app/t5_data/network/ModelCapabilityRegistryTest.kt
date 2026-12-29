package com.syarifai.app.t5_data.network

import com.syarifai.app.t4_domain.model.ModelCapabilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelCapabilityRegistryTest {
    @Test
    fun unknownModelHasNoImplicitCapabilities() {
        val registry = ModelCapabilityRegistry()
        assertNull(registry.get("provider-x", "model-y"))
    }

    @Test
    fun registeredCapabilitiesAreReturnedExactly() {
        val registry = ModelCapabilityRegistry()
        val capabilities = ModelCapabilities(
            supportsText = true,
            supportsImages = true,
            supportsDocuments = false,
            supportsAudioInput = false
        )
        registry.register("provider-x", "model-y", capabilities)
        assertEquals(capabilities, registry.get("provider-x", "model-y"))
    }

    @Test
    fun registrationIsScopedToProviderAndModel() {
        val registry = ModelCapabilityRegistry()
        registry.register("provider-x", "model-y", ModelCapabilities(supportsImages = true))
        assertNull(registry.get("provider-z", "model-y"))
        assertNull(registry.get("provider-x", "model-z"))
    }
}
