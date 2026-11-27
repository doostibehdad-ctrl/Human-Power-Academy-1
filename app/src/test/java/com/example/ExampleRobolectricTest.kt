package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.humanpoweracademy.core.model.AscentStage
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Human Power Academy", appName)
  }

  @Test
  fun `ascent stages match official seven stage specification`() {
    val expectedIds =
      listOf(
        "ASCENT_01_SEE",
        "ASCENT_02_UNDERSTAND",
        "ASCENT_03_CONNECT",
        "ASCENT_04_INFLUENCE",
        "ASCENT_05_NAVIGATE",
        "ASCENT_06_INTEGRATE",
        "ASCENT_07_MASTERY",
      )
    assertEquals(expectedIds, AscentStage.entries.map { it.stableId })
  }
}
