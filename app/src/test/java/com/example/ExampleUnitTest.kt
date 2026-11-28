package com.example

import com.example.data.AiQuizRepository
import com.example.data.FallbackQuestionBank
import com.example.data.GuestQuizRepository
import com.example.domain.model.LifelineType
import com.example.domain.model.RoomStatus
import com.example.utils.QrCodeGenerator
import com.example.viewmodel.CreateRoomViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun `extractRoomCode parses plain 6 digit code and quizai URI`() {
    assertEquals("482910", QrCodeGenerator.extractRoomCode("482910"))
    assertEquals("482910", QrCodeGenerator.extractRoomCode("quizai://room/482910"))
    assertEquals("901234", QrCodeGenerator.extractRoomCode("https://quiz.example/join?roomCode=901234"))
    assertNull(QrCodeGenerator.extractRoomCode("invalid-qr-payload"))
  }

  @Test
  fun `dataset question bank contains 90 unique QA pairs and generates 4-option quizzes`() {
    assertEquals(90, FallbackQuestionBank.datasetEntries.size)
    assertTrue(FallbackQuestionBank.datasetEntries.all { it.question.isNotBlank() && it.correctAnswer.isNotBlank() })

    val geoSeeds = FallbackQuestionBank.sampleDatasetEntries(listOf("Geography"), 10)
    assertEquals(10, geoSeeds.size)
    assertTrue(geoSeeds.all { it.category == "Geography" })

    val (questions, backups) = FallbackQuestionBank.generateQuiz(listOf("Space"), count = 15)
    assertEquals(15, questions.size)
    assertEquals(5, backups.size)
    assertTrue(questions.all { it.options.size == 4 && it.correctIndex in 0..3 && it.prompt.isNotBlank() })

    val (suddenDeath, _) = FallbackQuestionBank.generateSuddenDeathQuestions(listOf("Science"))
    assertEquals(5, suddenDeath.size)
  }

  @Test
  fun `create room viewmodel has empty default topics, supports custom topics, dropped text, and clamps 10 to 20`() {
    val vm = CreateRoomViewModel(
      aiRepository = AiQuizRepository(),
      firestoreRepository = GuestQuizRepository()
    )
    assertEquals(10, vm.uiState.value.questionCount)
    assertTrue(vm.uiState.value.selectedTopics.isEmpty())

    vm.setQuestionCount(4)
    assertEquals(10, vm.uiState.value.questionCount)

    vm.setQuestionCount(16)
    assertEquals(16, vm.uiState.value.questionCount)

    vm.setQuestionCount(50)
    assertEquals(20, vm.uiState.value.questionCount)

    vm.onCustomTopicInputChanged("Astronomy")
    vm.addCustomTopic()
    assertEquals(listOf("Astronomy"), vm.uiState.value.selectedTopics)
    assertEquals("", vm.uiState.value.customTopicInput)

    vm.toggleTopic("Astronomy")
    assertTrue(vm.uiState.value.selectedTopics.isEmpty())

    vm.onTextDropped("Photosynthesis converts light energy into chemical energy inside chloroplasts.", "BioNotes.txt")
    assertEquals("BioNotes.txt", vm.uiState.value.pdfFileName)
    assertTrue(vm.uiState.value.pdfExtractedText.contains("Photosynthesis"))
  }

  @Test
  fun `guest repository creates solo room and starts quiz with 1 player`() = runBlocking {
    val repo = GuestQuizRepository(initialDisplayName = "AlexGuest")
    val profile = repo.observeUserProfile(GuestQuizRepository.GUEST_UID).first()
    assertNotNull(profile)
    assertEquals("AlexGuest", profile?.username)

    val (qs, backups) = FallbackQuestionBank.generateQuiz(listOf("Geography"), count = 10)
    val roomCode = repo.createRoom(profile!!, listOf("Geography"), "", qs, backups).getOrThrow()

    val lobbyRoom = repo.observeRoom(roomCode).first()
    assertNotNull(lobbyRoom)
    assertEquals(1, lobbyRoom!!.playerIds.size)
    assertEquals(RoomStatus.LOBBY, lobbyRoom.roomStatus)

    val startResult = repo.startQuiz(roomCode, lobbyRoom)
    assertTrue(startResult.isSuccess)

    val playingRoom = repo.observeRoom(roomCode).first()!!
    assertEquals(RoomStatus.PLAYING, playingRoom.roomStatus)

    val player = playingRoom.players[GuestQuizRepository.GUEST_UID]!!
    assertTrue(repo.activateLifeline(roomCode, playingRoom, player, LifelineType.OPTION_SHUFFLE, 0).isSuccess)
    assertEquals(1, repo.observeLifelines(roomCode, GuestQuizRepository.GUEST_UID).first().size)

    assertTrue(repo.submitPlayerAnswer(roomCode, 0, 0, 150L, 2000L, isCorrect = true, eliminatedInSuddenDeath = false).isSuccess)
    val updatedPlayer = repo.observeRoom(roomCode).first()!!.players[GuestQuizRepository.GUEST_UID]!!
    assertEquals(150L, updatedPlayer.score)
  }
}
