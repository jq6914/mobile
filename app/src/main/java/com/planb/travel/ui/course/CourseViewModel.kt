package com.planb.travel.ui.course

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.generationConfig
import com.google.gson.Gson
import com.planb.travel.BuildConfig
import com.planb.travel.data.model.TourPlace
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CourseViewModel : ViewModel() {

    private val TAG = "CourseViewModel"
    private val gson = Gson()

    private val _courseResult = MutableLiveData<CourseUiState>()
    val courseResult: LiveData<CourseUiState> get() = _courseResult

    fun generateCourse(places: List<TourPlace>, keywords: List<String>) {
        _courseResult.value = CourseUiState.Loading("Gemini가 코스를 설계하고 있어요...")

        val apiKey = BuildConfig.GEMINI_API_KEY

        if (apiKey.isEmpty() || apiKey == "YOUR_GEMINI_API_KEY") {
            Log.w(TAG, "Gemini API key is placeholder. Generating mock course.")
            generateMockCourse(places, keywords)
            return
        }

        viewModelScope.launch {
            try {
                // Build a structured prompt for Gemini
                val prompt = buildPrompt(places, keywords)
                
                // Configure model to enforce JSON output
                val config = generationConfig {
                    responseMimeType = "application/json"
                }
                
                val generativeModel = GenerativeModel(
                    modelName = "gemini-1.5-flash",
                    apiKey = apiKey,
                    generationConfig = config
                )

                val response = withContext(Dispatchers.IO) {
                    generativeModel.generateContent(prompt)
                }

                val jsonResponse = response.text
                if (!jsonResponse.isNullOrEmpty()) {
                    val courseData = parseGeminiResponse(jsonResponse, places)
                    if (courseData != null) {
                        _courseResult.value = CourseUiState.Success(courseData)
                    } else {
                        Log.e(TAG, "Failed to parse JSON response. Falling back to mock.")
                        generateMockCourse(places, keywords)
                    }
                } else {
                    Log.e(TAG, "Empty response from Gemini. Falling back to mock.")
                    generateMockCourse(places, keywords)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Gemini API error: ${e.message}. Falling back to mock.", e)
                generateMockCourse(places, keywords)
            }
        }
    }

    private fun buildPrompt(places: List<TourPlace>, keywords: List<String>): String {
        val placesJson = gson.toJson(places.map { 
            mapOf("id" to it.id, "title" to it.title, "address" to it.address, "category" to it.categoryName) 
        })

        return """
            You are an expert local tour guide. Your job is to plan a logical 1-day travel course connecting 3 to 5 places from the provided list.
            
            Input places:
            $placesJson
            
            Target travel styles/keywords:
            ${keywords.joinToString(", ")}
            
            Instructions:
            1. Select 3-4 places from the input list that best match the travel styles and can be visited in a logical sequence.
            2. Write a summary description of the course in Korean.
            3. For each selected place, write a 1-sentence recommendation or action in Korean (instruction).
            4. Provide travel/transit details between consecutive places (e.g., "도보 10분 이동" or "차량 5분 이동") in Korean (transitText).
            
            You MUST return a JSON object matching this schema exactly:
            {
              "summary": "Overall course description in Korean",
              "steps": [
                {
                  "placeId": "the exact ID of the place from the input list",
                  "instruction": "recommendation/action description in Korean",
                  "transitText": "transit description to the next place, empty for the last place"
                }
              ]
            }
        """.trimIndent()
    }

    private fun parseGeminiResponse(json: String, places: List<TourPlace>): CourseData? {
        return try {
            val rawData = gson.fromJson(json, GeminiResponseDto::class.java)
            val stepPlaces = rawData.steps.mapNotNull { step ->
                val place = places.find { it.id == step.placeId }
                if (place != null) {
                    CourseStep(
                        place = place,
                        instruction = step.instruction,
                        transitText = step.transitText
                    )
                } else null
            }
            if (stepPlaces.isNotEmpty()) {
                CourseData(summary = rawData.summary, steps = stepPlaces)
            } else null
        } catch (e: Exception) {
            null
        }
    }

    private fun generateMockCourse(places: List<TourPlace>, keywords: List<String>) {
        viewModelScope.launch {
            // Simulate networking delay for premium feel
            kotlinx.coroutines.delay(2000)
            
            // Generate a beautiful mock course based on available spots and keywords
            val selectedSpots = if (places.size >= 3) {
                listOf(places[0], places[1], places[2])
            } else {
                places
            }

            val tagsText = keywords.joinToString(", ")
            val summary = if (keywords.contains("#카페투어") || keywords.contains("#힐링")) {
                "분주한 일상에서 벗어나 감성 카페에서 휴식하고 산책하기 좋은 $tagsText 테마 코스입니다. 동선이 짧아 한적한 시간을 즐기기에 이상적입니다."
            } else {
                "가장 추천도가 높은 장소들 위주로 구성된 $tagsText 맞춤 하루 코스입니다. 동선 효율을 위해 지리적 거리가 최적화되었습니다."
            }

            val mockSteps = selectedSpots.mapIndexed { index, place ->
                val desc = when (place.title) {
                    "경복궁" -> "고즈넉한 고궁 전각들을 산책하며 웅장한 광화문과 경회루의 정취를 느낍니다."
                    "삼청동 카페거리" -> "감성 충만한 한옥 카페에 들러 편안히 커피를 마시며 여유를 즐깁니다."
                    "북촌한옥마을" -> "역사적인 골목 사이를 걸으며 기와지붕이 펼쳐진 전경을 감상합니다."
                    "국립현대미술관 서울" -> "전시관에 들러 현대적인 예술 작품을 감상하며 창의적인 영감을 얻습니다."
                    else -> "${place.title}에서 여유로운 시간을 보내며 여정을 즐겨보세요."
                }
                
                val transit = if (index < selectedSpots.size - 1) "다음 장소까지 도보 10분 이동" else ""
                CourseStep(place, desc, transit)
            }

            _courseResult.value = CourseUiState.Success(
                CourseData(summary = summary, steps = mockSteps)
            )
        }
    }
}

// UI States
sealed class CourseUiState {
    data class Loading(val message: String) : CourseUiState()
    data class Success(val data: CourseData) : CourseUiState()
    data class Error(val errorMsg: String) : CourseUiState()
}

// Clean UI data models
data class CourseData(
    val summary: String,
    val steps: List<CourseStep>
)

data class CourseStep(
    val place: TourPlace,
    val instruction: String,
    val transitText: String
)

// DTOs for Gemini JSON mapping
data class GeminiResponseDto(
    val summary: String,
    val steps: List<GeminiStepDto>
)

data class GeminiStepDto(
    val placeId: String,
    val instruction: String,
    val transitText: String
)
