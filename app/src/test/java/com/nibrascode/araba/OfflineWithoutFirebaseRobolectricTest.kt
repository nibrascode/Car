package com.nibrascode.araba

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nibrascode.araba.core.database.CarCareDatabase
import com.nibrascode.araba.core.datastore.UserPreferencesRepository
import com.nibrascode.araba.core.firebase.FirebaseAvailability
import com.nibrascode.araba.core.firebase.configureAppCheck
import com.nibrascode.araba.core.i18n.LocalizedStringsProvider
import com.nibrascode.araba.core.i18n.PrivacyStringsEn
import com.nibrascode.araba.core.model.AppLanguage
import com.nibrascode.araba.data.repository.AiAutomotiveRepository
import com.nibrascode.araba.data.repository.AiRateLimiter
import com.nibrascode.araba.data.repository.AiUnavailableException
import com.nibrascode.araba.data.repository.FirestoreSyncRepository
import com.nibrascode.araba.data.repository.GoogleSignInOutcome
import com.nibrascode.araba.data.repository.SharedGarageRepository
import com.nibrascode.araba.data.repository.SharedGaragesStreamState
import dagger.Lazy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The repository ships without google-services.json. These tests make sure cloud, sharing and AI
 * code paths report "not configured" instead of crashing, so all local features keep working.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfflineWithoutFirebaseRobolectricTest {

  private lateinit var context: Context
  private lateinit var database: CarCareDatabase
  private lateinit var availability: FirebaseAvailability
  private lateinit var strings: LocalizedStringsProvider
  private val mustNotBeCalled = Lazy<Nothing> { fail("Firebase must not be touched when not configured"); error("unreachable") }

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    database = Room.inMemoryDatabaseBuilder(context, CarCareDatabase::class.java).allowMainThreadQueries().build()
    availability = FirebaseAvailability(context)
    strings = LocalizedStringsProvider(UserPreferencesRepository(context))
  }

  @After
  fun tearDown() = database.close()

  @Test
  fun firebaseIsReportedAsNotConfigured() {
    assertFalse(availability.isConfigured)
    configureAppCheck(context, null) // must not throw
  }

  @Test
  fun cloudSyncDegradesGracefully() = runTest {
    @Suppress("UNCHECKED_CAST")
    val repo = FirestoreSyncRepository(
      mustNotBeCalled as Lazy<com.google.firebase.firestore.FirebaseFirestore>,
      mustNotBeCalled as Lazy<com.google.firebase.auth.FirebaseAuth>,
      database,
      availability,
      strings,
    )
    assertFalse(repo.isCloudConfigured)
    assertNull(repo.observeAuthState().first())
    val signIn = repo.signInWithGoogle(context)
    assertTrue(signIn is GoogleSignInOutcome.Failure)
    assertEquals(PrivacyStringsEn.cloudNotConfigured, (signIn as GoogleSignInOutcome.Failure).message)
    assertTrue(repo.pushToCloud().isFailure)
    assertTrue(repo.pullFromCloud().isFailure)
    repo.signOut(context)
    assertEquals(0 to 0, repo.getLocalEntityCounts())
  }

  @Test
  fun sharedGarageDegradesGracefully() = runTest {
    @Suppress("UNCHECKED_CAST")
    val repo = SharedGarageRepository(
      mustNotBeCalled as Lazy<com.google.firebase.firestore.FirebaseFirestore>,
      mustNotBeCalled as Lazy<com.google.firebase.auth.FirebaseAuth>,
      availability,
    )
    val states = repo.observeMyGarages("uid").toList()
    assertEquals(listOf(SharedGaragesStreamState.Ready(emptyList())), states)
    assertTrue(repo.createGarage("Family", "Car").isFailure)
  }

  @Test
  fun aiReportsNotConfigured() = runTest {
    val repo = AiAutomotiveRepository(availability, AiRateLimiter(), strings)
    assertFalse(repo.isConfigured)
    try {
      repo.streamDiagnosis(AppLanguage.ENGLISH, "noise", emptyList(), null, emptyList(), emptyList(), null, null).toList()
      fail("expected AiUnavailableException")
    } catch (e: AiUnavailableException) {
      assertEquals(PrivacyStringsEn.aiNotConfigured, e.message)
    }
  }

  @Test
  fun rateLimiterBlocksBursts() {
    var now = 0L
    val limiter = AiRateLimiter(perMinute = 3, perDay = 5, clock = { now })
    repeat(3) { assertTrue(limiter.tryAcquire()) }
    assertFalse(limiter.tryAcquire())
    now += 61_000
    assertTrue(limiter.tryAcquire())
    assertTrue(limiter.tryAcquire())
    now += 61_000
    assertFalse("daily cap", limiter.tryAcquire())
    now += 24 * 60 * 60_000L
    assertTrue(limiter.tryAcquire())
  }
}
