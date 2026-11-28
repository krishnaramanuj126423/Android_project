package com.example.data

import com.example.domain.model.Question

data class DatasetQuestionSeed(
    val question: String,
    val correctAnswer: String,
    val category: String
)

object FallbackQuestionBank {

    val datasetEntries: List<DatasetQuestionSeed> = listOf(
        DatasetQuestionSeed("What is the capital of France?", "Paris", "Geography"),
        DatasetQuestionSeed("What is the capital of Germany?", "Berlin", "Geography"),
        DatasetQuestionSeed("Who wrote 'To Kill a Mockingbird'?", "Harper-Lee", "Literature"),
        DatasetQuestionSeed("What is the largest planet in our solar system?", "Jupiter", "Space"),
        DatasetQuestionSeed("What is the boiling point of water in Celsius?", "100", "Science"),
        DatasetQuestionSeed("Who painted the Mona Lisa?", "Leonardo-da-Vinci", "Art"),
        DatasetQuestionSeed("What is the square root of 64?", "8", "Math"),
        DatasetQuestionSeed("What is the chemical symbol for gold?", "Au", "Chemistry"),
        DatasetQuestionSeed("Which year did World War II end?", "1945", "History"),
        DatasetQuestionSeed("What is the longest river in the world?", "Nile", "Geography"),
        DatasetQuestionSeed("What is the capital of Japan?", "Tokyo", "Geography"),
        DatasetQuestionSeed("Who developed the theory of relativity?", "Albert-Einstein", "Physics"),
        DatasetQuestionSeed("What is the freezing point of water in Fahrenheit?", "32", "Science"),
        DatasetQuestionSeed("Which planet is known as the Red Planet?", "Mars", "Space"),
        DatasetQuestionSeed("Who is the author of '1984'?", "George-Orwell", "Literature"),
        DatasetQuestionSeed("What is the currency of the United Kingdom?", "Pound", "Economics"),
        DatasetQuestionSeed("What is the capital of India?", "Delhi", "Geography"),
        DatasetQuestionSeed("Who discovered gravity?", "Newton", "Physics"),
        DatasetQuestionSeed("How many continents are there on Earth?", "7", "Geography"),
        DatasetQuestionSeed("Which gas do plants use for photosynthesis?", "CO2", "Biology"),
        DatasetQuestionSeed("What is the smallest prime number?", "2", "Math"),
        DatasetQuestionSeed("Who invented the telephone?", "Alexander-Graham-Bell", "History"),
        DatasetQuestionSeed("What is the capital of Australia?", "Canberra", "Geography"),
        DatasetQuestionSeed("Which ocean is the largest?", "Pacific-Ocean", "Geography"),
        DatasetQuestionSeed("What is the speed of light in vacuum?", "299,792,458m/s", "Physics"),
        DatasetQuestionSeed("Which language is spoken in Brazil?", "Portuguese", "Geography"),
        DatasetQuestionSeed("Who discovered penicillin?", "Alexander-Fleming", "Science"),
        DatasetQuestionSeed("What is the capital of Canada?", "Ottawa", "Geography"),
        DatasetQuestionSeed("What is the largest mammal on Earth?", "Whale", "Biology"),
        DatasetQuestionSeed("Which element has the atomic number 1?", "Hydrogen", "Chemistry"),
        DatasetQuestionSeed("What is the tallest mountain in the world?", "Everest", "Geography"),
        DatasetQuestionSeed("Which city is known as the Big Apple?", "NewYork", "Geography"),
        DatasetQuestionSeed("How many planets are in the Solar System?", "8", "Space"),
        DatasetQuestionSeed("Who painted 'Starry Night'?", "vangogh", "Art"),
        DatasetQuestionSeed("What is the chemical formula of water?", "H2O", "Chemistry"),
        DatasetQuestionSeed("What is the capital of Italy?", "Rome", "Geography"),
        DatasetQuestionSeed("Which country is famous for sushi?", "Japan", "Culture"),
        DatasetQuestionSeed("Who was the first person to step on the Moon?", "Armstrong", "Space"),
        DatasetQuestionSeed("What is the main ingredient in guacamole?", "Avocado", "Food"),
        DatasetQuestionSeed("How many sides does a hexagon have?", "6", "Math"),
        DatasetQuestionSeed("What is the currency of China?", "Yuan", "Economics"),
        DatasetQuestionSeed("Who wrote 'Pride and Prejudice'?", "Jane-Austen", "Literature"),
        DatasetQuestionSeed("What is the chemical symbol for iron?", "Fe", "Chemistry"),
        DatasetQuestionSeed("What is the hardest natural substance on Earth?", "Diamond", "Science"),
        DatasetQuestionSeed("Which continent is the largest by area?", "Asia", "Geography"),
        DatasetQuestionSeed("Who was the first President of the United States?", "George-Washington", "History"),
        DatasetQuestionSeed("Which bird is known for its ability to mimic sounds?", "Parrot", "Biology"),
        DatasetQuestionSeed("What is the longest-running animated TV show?", "Simpsons", "Pop Culture"),
        DatasetQuestionSeed("What is the smallest country in the world?", "VaticanCity", "Geography"),
        DatasetQuestionSeed("Which planet has the most moons?", "Saturn", "Space"),
        DatasetQuestionSeed("Who wrote 'Romeo and Juliet'?", "Shakespeare", "Literature"),
        DatasetQuestionSeed("What is the main gas in Earth's atmosphere?", "Nitrogen", "Science"),
        DatasetQuestionSeed("How many bones are in the adult human body?", "206", "Biology"),
        DatasetQuestionSeed("Which metal is a liquid at room temperature?", "Mercury", "Chemistry"),
        DatasetQuestionSeed("What is the capital of Russia?", "Moscow", "Geography"),
        DatasetQuestionSeed("Who discovered electricity?", "Benjamin-Franklin", "History"),
        DatasetQuestionSeed("Which is the second-largest country by land area?", "Canada", "Geography"),
        DatasetQuestionSeed("What is the color of a ripe banana?", "Yellow", "General"),
        DatasetQuestionSeed("Which month has 28 days in a common year?", "February", "General"),
        DatasetQuestionSeed("What is the study of living organisms called?", "Biology", "Biology"),
        DatasetQuestionSeed("Which country is home to the Great Wall?", "China", "Geography"),
        DatasetQuestionSeed("What do bees collect from flowers?", "Nectar", "Biology"),
        DatasetQuestionSeed("What is the opposite of 'day'?", "Night", "General"),
        DatasetQuestionSeed("What is the capital of South Korea?", "Seoul", "Geography"),
        DatasetQuestionSeed("Who invented the light bulb?", "Edison", "History"),
        DatasetQuestionSeed("Which gas do humans breathe in for survival?", "Oxygen", "Biology"),
        DatasetQuestionSeed("What is the square root of 144?", "12", "Math"),
        DatasetQuestionSeed("Which country has the pyramids of Giza?", "Egypt", "Geography"),
        DatasetQuestionSeed("Which sea creature has eight arms?", "Octopus", "Biology"),
        DatasetQuestionSeed("Which holiday is celebrated on December 25?", "Christmas", "Culture"),
        DatasetQuestionSeed("What is the currency of Japan?", "Yen", "Economics"),
        DatasetQuestionSeed("How many legs does a spider have?", "8", "Biology"),
        DatasetQuestionSeed("Which sport uses a net, ball, and hoop?", "Basketball", "Sports"),
        DatasetQuestionSeed("Which country is famous for its kangaroos?", "Australia", "Geography"),
        DatasetQuestionSeed("Who was the first female Prime Minister of the UK?", "MargaretThatcher", "History"),
        DatasetQuestionSeed("Which is the fastest land animal?", "Cheetah", "Biology"),
        DatasetQuestionSeed("What is the first element on the periodic table?", "Hydrogen", "Chemistry"),
        DatasetQuestionSeed("What is the capital of Spain?", "Madrid", "Geography"),
        DatasetQuestionSeed("Which planet is the closest to the Sun?", "Mercury", "Space"),
        DatasetQuestionSeed("Who is known as the father of computers?", "CharlesBabbage", "Technology"),
        DatasetQuestionSeed("What is the capital of Mexico?", "MexicoCity", "Geography"),
        DatasetQuestionSeed("How many colors are in a rainbow?", "7", "Science"),
        DatasetQuestionSeed("Which musical instrument has black and white keys?", "Piano", "Music"),
        DatasetQuestionSeed("Who discovered the Americas in 1492?", "ChristopherColumbus", "History"),
        DatasetQuestionSeed("Which Disney character has a long nose and grows it when lying?", "Pinocchio", "Pop Culture"),
        DatasetQuestionSeed("Who directed the movie 'Titanic'?", "JamesCameron", "Pop Culture"),
        DatasetQuestionSeed("Which superhero is also known as the Dark Knight?", "Batman", "Pop Culture"),
        DatasetQuestionSeed("What is the capital of Brazil?", "Brasilia", "Geography"),
        DatasetQuestionSeed("Which fruit is known as the king of fruits?", "Mango", "Food"),
        DatasetQuestionSeed("Which country is known for the Eiffel Tower?", "France", "Geography")
    )

    fun sampleDatasetEntries(topics: List<String>, count: Int): List<DatasetQuestionSeed> {
        val targetCount = count.coerceIn(1, datasetEntries.size)
        val normalized = topics.map { it.trim().lowercase() }.filter { it.isNotBlank() }

        if (normalized.isEmpty()) {
            return datasetEntries.shuffled().take(targetCount)
        }

        val matching = datasetEntries.filter { entry ->
            normalized.any { t ->
                entry.category.lowercase().contains(t) ||
                    entry.question.lowercase().contains(t) ||
                    entry.correctAnswer.lowercase().contains(t)
            }
        }.shuffled()

        val remaining = (datasetEntries - matching.toSet()).shuffled()
        return (matching + remaining).take(targetCount)
    }

    fun generateQuiz(topics: List<String>, count: Int): Pair<List<Question>, List<Question>> {
        val safeCount = count.coerceIn(1, 20)
        val sampled = sampleDatasetEntries(topics, safeCount + 5)
        val allAnswers = datasetEntries.map { it.correctAnswer }.distinct()

        fun toQuestion(idx: Int, seed: DatasetQuestionSeed): Question {
            val sameCategoryDistractors = datasetEntries
                .filter { it.category == seed.category && !it.correctAnswer.equals(seed.correctAnswer, ignoreCase = true) }
                .map { it.correctAnswer }
                .distinct()
                .shuffled()

            val extraDistractors = allAnswers
                .filter { !it.equals(seed.correctAnswer, ignoreCase = true) && it !in sameCategoryDistractors }
                .shuffled()

            val distractors = (sameCategoryDistractors + extraDistractors).take(3)
            val options = (distractors + seed.correctAnswer).shuffled()
            val correctIdx = options.indexOf(seed.correctAnswer).coerceIn(0, 3).toLong()

            return Question(
                questionIndex = idx.toLong(),
                prompt = seed.question,
                options = options,
                correctIndex = correctIdx,
                explanation = "The correct answer is ${seed.correctAnswer}.",
                topic = seed.category
            )
        }

        val main = sampled.take(safeCount).mapIndexed { idx, seed -> toQuestion(idx, seed) }
        val backups = sampled.drop(safeCount).take(5).mapIndexed { idx, seed -> toQuestion(idx, seed) }
            .ifEmpty {
                datasetEntries.shuffled().take(5).mapIndexed { idx, seed -> toQuestion(idx, seed) }
            }
        return main to backups
    }

    fun generateSuddenDeathQuestions(topics: List<String>): Pair<List<Question>, List<Question>> {
        return generateQuiz(topics, 5)
    }
}
