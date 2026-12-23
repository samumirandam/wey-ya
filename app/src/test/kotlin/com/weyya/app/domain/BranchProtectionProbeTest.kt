package com.weyya.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BranchProtectionProbeTest {

    @Test
    fun `fails on purpose to prove that a red PR cannot merge`() {
        assertThat(true).isFalse()
    }
}
