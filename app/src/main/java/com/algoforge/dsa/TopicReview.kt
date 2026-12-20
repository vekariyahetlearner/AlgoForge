package com.algoforge.dsa

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal data class ReviewQuestion(
    val prompt: String, val choices: List<String>, val answer: Int, val explanation: String,
)

internal data class TopicReview(val summary: String, val questions: List<ReviewQuestion>)

internal fun Context.readTopicReviews(): Map<String, TopicReview> {
    val root = assets.open("topic_reviews.json").bufferedReader().use { JSONObject(it.readText()) }
    return root.keys().asSequence().associateWith { name ->
        val entry = root.getJSONObject(name)
        val questions = entry.getJSONArray("questions")
        TopicReview(entry.getString("summary"), List(questions.length()) { i ->
            val q = questions.getJSONObject(i)
            val choices = q.getJSONArray("choices")
            ReviewQuestion(q.getString("prompt"), List(choices.length()) { choices.getString(it) },
                q.getInt("answer"), q.getString("explanation"))
        })
    }
}

internal data class ReviewProgress(val answers: List<Int> = emptyList(), val best: Int = -1) {
    fun score(review: TopicReview) = answers.indices.count { answers[it] == review.questions[it].answer }

    fun choose(review: TopicReview, index: Int, choice: Int): ReviewProgress {
        if (index != answers.size || choice !in review.questions.getOrNull(index)?.choices.orEmpty().indices) return this
        val next = copy(answers = answers + choice)
        return if (next.answers.size == review.questions.size) next.copy(best = maxOf(best, next.score(review))) else next
    }

    fun retry() = copy(answers = emptyList())
}

internal class ReviewStore(context: Context, private val name: String) {
    private val prefs = context.getSharedPreferences("topic_reviews_v1", Context.MODE_PRIVATE)

    fun load(review: TopicReview): ReviewProgress {
        val answers = prefs.getString(name, "").orEmpty().split(',').map { it.toIntOrNull() ?: -1 }
        val valid = answers.size <= review.questions.size &&
            answers.indices.all { answers[it] in review.questions[it].choices.indices }
        return ReviewProgress(if (valid) answers else emptyList(), prefs.getInt("best/$name", -1))
    }

    fun save(progress: ReviewProgress) {
        prefs.edit().putString(name, progress.answers.joinToString(","))
            .putInt("best/$name", progress.best).apply()
    }
}

@Composable internal fun TopicReviewLink(topic: Topic, nav: NavHostController) {
    ListLink("Revision & quiz", "Quick recap and practice questions", Icons.Outlined.Quiz, Yellow) {
        nav.navigate("topicReview/${Uri.encode(topic.name)}")
    }
}


@Composable internal fun TopicReviewScreen(vm: AlgoViewModel, nav: NavHostController, topic: Topic) {
    LaunchedEffect(topic) { vm.opened("topicReview/${Uri.encode(topic.name)}") }
    val context = LocalContext.current.applicationContext
    val reviews by produceState<Map<String, TopicReview>?>(null, context) {
        value = withContext(Dispatchers.IO) { context.readTopicReviews() }
    }
    Column(Modifier.fillMaxSize()) {
        val review = reviews?.get(topic.name)
        TopLine(nav, "Revision & quiz") {
            if (review!=null) AskButton { HelpContext(topic.name,review.summary) }
        }
        if (review == null) {
            Meta(if (reviews == null) "Loading review…" else "Review unavailable", Modifier.padding(FeedPadding))
        } else key(topic.name) {
            val store = remember(context, topic.name) { ReviewStore(context, topic.name) }
            var progress by remember(store, review) { mutableStateOf(store.load(review)) }
            fun update(next: ReviewProgress) {
                if (next.answers.size == review.questions.size) vm.completedQuiz(topic.name)
                store.save(next)
                progress = next
            }
            val scroll = rememberScrollState(vm.sessions.getInt("quiz/${topic.name}", 0))
            DisposableEffect(scroll) {
                onDispose { vm.sessions.edit().putInt("quiz/${topic.name}", scroll.value).apply() }
            }
            val scope = rememberCoroutineScope()
            val total = review.questions.size
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(FeedPadding), verticalArrangement = FeedGap) {
                Title(topic.name)
                ForgeCard(Mint) {
                    Label("Quick recap")
                    ReviewText(review.summary)
                }
                Title("Quiz", 22)
                Meta("${progress.answers.size} of $total answered" +
                    if (progress.best >= 0) "  ·  Best ${progress.best}/$total" else "")
                review.questions.take(progress.answers.size + 1).forEachIndexed { i, question ->
                    QuestionCard(i, question, progress.answers.getOrNull(i)) { choice ->
                        update(progress.choose(review, i, choice))
                    }
                }
                if (progress.answers.size == total) {
                    val score = progress.score(review)
                    ForgeCard(if (score == total) Mint else Cream) {
                        Title("$score of $total correct", 21)
                        Spacer(Modifier.height(12.dp))
                        ForgeButton("Retry quiz", {
                            update(progress.retry())
                            scope.launch { scroll.scrollTo(0) }
                        }, fullWidth = true)
                    }
                }
            }
        }
    }
}

@Composable private fun ReviewText(value: String) {
    Text(value, Modifier.padding(top = 8.dp), color = Ink, fontSize = 16.sp, lineHeight = 24.sp)
}

@Composable private fun QuestionCard(index: Int, q: ReviewQuestion, selected: Int?, choose: (Int) -> Unit) {
    ForgeCard(Paper) {
        Label("Question ${index + 1}")
        Title(q.prompt, 18, Modifier.padding(vertical = 12.dp))
        q.choices.forEachIndexed { i, option ->
            val correct = selected != null && i == q.answer
            val color = if (correct) Mint else if (i == selected) Pink else Paper
            val prefix = when {
                correct && i == selected -> "Your answer · Correct"
                correct -> "Correct answer"
                i == selected -> "Your answer"
                else -> null
            }
            Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).plate(color, 12)
                .then(if (selected == null) Modifier.clickable(role = Role.Button) { choose(i) } else Modifier)
                .padding(12.dp)) {
                if (prefix != null) Label(prefix)
                Text("${'A' + i}.  $option", color = Ink, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
        if (selected != null) {
            Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                Label(if (selected == q.answer) "Correct" else "Incorrect")
                ReviewText(q.explanation)
            }
        }
    }
}
