package com.algoforge.dsa

data class ParsedExample(
    val number: Int,
    val title: String,
    val input: String,
    val output: String,
    val note: String? = null,
    val isAccessibleLabel: Boolean = false,
)

data class ParsedTraceTable(
    val headers: List<String>,
    val rows: List<List<String>>,
)

data class VariableSnapshot(
    val name: String,
    val value: String,
)

data class ParsedWalkthroughStep(
    val stepNumber: Int,
    val description: String,
    val variables: List<VariableSnapshot>,
    val codeBlock: String? = null,
)

data class ParsedWalkthrough(
    val exampleNumber: Int?,
    val title: String,
    val inputBanner: String? = null,
    val table: ParsedTraceTable? = null,
    val steps: List<ParsedWalkthroughStep> = emptyList(),
    val resultSummary: String? = null,
)

data class ParsedComplexity(
    val timeLabel: String,
    val timeQualifier: String? = null,
    val spaceLabel: String,
    val spaceQualifier: String? = null,
    val fullSummary: String,
    val reasoningBullets: List<String>,
)

data class CppSignatureInfo(
    val returnType: String,
    val methodName: String,
    val parameters: List<String>,
)

data class ParsedProblemDetail(
    val statement: String,
    val inputSpec: String?,
    val outputSpec: String?,
    val constraints: List<String>,
    val examples: List<ParsedExample>,
    val examplesNote: String?,
    val examplesHeading: String,
    val draftDifficulty: String?,
    val draftPattern: String?,
    val accessNote: String?,
    val interfaceNote: String?,
    val draftReferenceLabel: String?,
    val draftReferenceUrl: String?,
    val approachTitle: String,
    val approachSummary: String,
    val keyOperations: List<String>,
    val walkthroughs: List<ParsedWalkthrough>,
    val complexity: ParsedComplexity,
    val edgeCases: List<String>,
    val validationNote: String?,
    val signature: CppSignatureInfo?,
    val patternRecognition: List<String> = emptyList(),
    val bruteForceSummary: String? = null,
    val bruteForceCode: String? = null,
    val codeWalkthroughLines: List<String> = emptyList(),
    val commonMistakes: List<String> = emptyList(),
)

fun cleanInlineMarkdown(raw: String): String =
    cleanMathText(raw)
        .replace("**", "")
        .replace("__", "")
        .trim()

internal fun cleanMathText(raw: String): String =
    raw.replace("\\\\(", "")
        .replace("\\\\)", "")
        .replace("\\(", "")
        .replace("\\)", "")
        .replace("\\times", "×")
        .replace("\\leq", "≤")
        .replace("\\geq", "≥")
        .replace("\\neq", "≠")
        .replace("\\infty", "∞")
        .replace("\\rightarrow", "→")
        .replace("\\leftarrow", "←")
        .replace("\\cdot", "·")

fun parseProblemDetail(
    placement: PlacementEntity,
    solution: SolutionVersionEntity?,
): ParsedProblemDetail {
    val body = solution?.body?.takeIf { it.isNotBlank() } ?: placement.body
    val problemBody = placement.body
    val code = solution?.code?.takeIf { it.isNotBlank() } ?: ""
    val lines = body.lines()
    val problemLines = problemBody.lines()

    val catalogStatement = extractBulletField(problemLines, "Problem summary")
        ?: extractParagraphField(problemLines, "Problem")
        ?: extractSectionBody(problemBody, "## 2. Problem Summary")
    val officialSummary = placement.summary.takeIf { it.isNotBlank() && !it.contains("paywalled on LeetCode", ignoreCase = true) }
        ?.let { summary -> Regex("(?i)\\bExample\\s+1\\s*:|\\bConstraints\\s*:").find(summary)?.let { summary.substring(0, it.range.first) } ?: summary }
        ?.trim()
    val rawStatement = officialSummary
        ?: catalogStatement?.takeUnless { it.contains("paywalled on LeetCode", ignoreCase = true) }
        ?: extractParagraphField(lines, "Problem")
        ?: extractBoldHeadingSection(body, "Problem")
        ?: extractBulletField(lines, "Problem summary")
        ?: catalogStatement
        ?: placement.summary
    val statement = cleanMathText(rawStatement).trim()

    val inputSpec = extractSectionBody(body, "### Input")?.takeIf { it.isNotBlank() }
        ?: extractBulletField(lines, "Input")
    val outputSpec = extractSectionBody(body, "### Output")?.takeIf { it.isNotBlank() }
        ?: extractBulletField(lines, "Output")
    val constraints = parseConstraints(problemBody, problemLines).ifEmpty { parseConstraints(body, lines) }

    val catalogExamples = parseExamples(problemLines, problemBody)
    val (examples, examplesNote, examplesHeading) = if (catalogExamples.examples.isNotEmpty()) catalogExamples else parseExamples(lines, body)
    val draftDifficulty = extractBulletField(problemLines, "Difficulty") ?: extractBulletField(lines, "Difficulty")
    val draftPattern = extractBulletField(lines, "Pattern")
        ?: extractBulletField(lines, "Primary pattern")
    val accessNote = extractBulletField(lines, "Access")
    val interfaceNote = extractBulletField(lines, "Interface note")
    val (refLabel, refUrl) = parseReferenceLink(problemLines, placement.officialUrl)

    val (approachTitle, approachSummary) = parseApproach(lines, body, draftPattern, interfaceNote)
    val patternRecognition = extractBulletListSection(body, "## B. Pattern recognition")
    val (bruteForceSummary, bruteForceCode) = parseBruteForce(body)
    val codeWalkthroughLines = extractBulletListSection(body, "## E. Code walkthrough")
    val algorithmSteps = extractAlgorithmSteps(body)
    val commonMistakes = extractBulletListSection(body, "## H. Common mistakes")
    val walkthroughs = parseWalkthroughs(body)
    val complexity = parseComplexity(lines, body, approachSummary)
    val edgeCases = parseEdgeCases(lines, body)
    val validationNote = extractParagraphField(lines, "Validation")
    val keyOperations = when {
        codeWalkthroughLines.isNotEmpty() -> codeWalkthroughLines
        algorithmSteps.isNotEmpty() -> algorithmSteps
        else -> buildKeyOperations(approachSummary, interfaceNote, edgeCases)
    }
    val signature = parseCppSignature(code)

    return ParsedProblemDetail(
        statement = statement,
        inputSpec = inputSpec,
        outputSpec = outputSpec,
        constraints = constraints,
        examples = examples,
        examplesNote = examplesNote,
        examplesHeading = examplesHeading,
        draftDifficulty = draftDifficulty,
        draftPattern = draftPattern,
        accessNote = accessNote,
        interfaceNote = interfaceNote,
        draftReferenceLabel = refLabel,
        draftReferenceUrl = refUrl,
        approachTitle = approachTitle,
        approachSummary = approachSummary,
        keyOperations = keyOperations,
        walkthroughs = walkthroughs,
        complexity = complexity,
        edgeCases = edgeCases,
        validationNote = validationNote,
        signature = signature,
        patternRecognition = patternRecognition,
        bruteForceSummary = bruteForceSummary,
        bruteForceCode = bruteForceCode,
        codeWalkthroughLines = codeWalkthroughLines,
        commonMistakes = commonMistakes,
    )
}

private fun extractBulletField(lines: List<String>, label: String): String? {
    val prefix = "- **$label:**"
    val line = lines.firstOrNull { it.trimStart().startsWith(prefix) } ?: return null
    return line.substringAfter(prefix).trim().takeIf { it.isNotBlank() }
}

private fun extractParagraphField(lines: List<String>, label: String): String? {
    val prefix = "**$label:**"
    val idx = lines.indexOfFirst { it.trimStart().startsWith(prefix) }
    if (idx < 0) return null
    val collected = mutableListOf(lines[idx].substringAfter(prefix).trim())
    for (j in (idx + 1) until lines.size) {
        val trimmed = lines[j].trim()
        if (trimmed.isBlank() || trimmed.startsWith("**") || trimmed.startsWith("- **") || trimmed.startsWith("#")) break
        collected.add(trimmed)
    }
    return collected.joinToString(" ").trim().takeIf { it.isNotBlank() }
}

private fun extractSectionBody(body: String, heading: String): String? {
    val lines = body.lines()
    val startIdx = lines.indexOfFirst { it.trim().equals(heading, ignoreCase = true) }
    if (startIdx < 0) return null
    val level = heading.takeWhile { it == '#' }.length
    val out = mutableListOf<String>()
    for (i in (startIdx + 1) until lines.size) {
        val trimmed = lines[i].trim()
        val lineLevel = trimmed.takeWhile { it == '#' }.length
        if (lineLevel in 1..level) break
        if (trimmed.startsWith("### ") && level == 2) break
        out.add(lines[i])
    }
    return out.joinToString("\n").trim().takeIf { it.isNotBlank() }
}

private fun extractFullLevel2Section(body: String, heading: String): String? {
    val lines = body.lines()
    val startIdx = lines.indexOfFirst { it.trim().equals(heading, ignoreCase = true) }
    if (startIdx < 0) return null
    val out = mutableListOf<String>()
    for (i in (startIdx + 1) until lines.size) {
        val trimmed = lines[i].trim()
        if (trimmed.startsWith("## ")) break
        out.add(lines[i])
    }
    return out.joinToString("\n").trim().takeIf { it.isNotBlank() }
}

private fun extractBulletListSection(body: String, heading: String): List<String> {
    val section = extractFullLevel2Section(body, heading) ?: return emptyList()
    return section.lines()
        .map { it.trim() }
        .filter { it.startsWith("- ") }
        .map { it.removePrefix("- ").trim() }
        .filter { it.isNotBlank() }
}

private fun parseBruteForce(body: String): Pair<String?, String?> {
    val section = extractFullLevel2Section(body, "## C. Brute-force solution") ?: return null to null
    val codeMatch = Regex("""```cpp\s*\n(.*?)```""", RegexOption.DOT_MATCHES_ALL).find(section)
    val code = codeMatch?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
    val prose = section
        .replace(Regex("""```.*?```""", RegexOption.DOT_MATCHES_ALL), "")
        .lines()
        .map { it.trim() }
        .filter { it.isNotBlank() && !it.startsWith("###") }
        .joinToString("\n")
        .trim()
        .takeIf { it.isNotBlank() }
    return prose to code
}

private fun parseReferenceLink(lines: List<String>, fallbackUrl: String): Pair<String?, String?> {
    val line = lines.firstOrNull { it.trimStart().startsWith("- **LeetCode:**") }
    if (line != null) {
        val match = Regex("""\[([^\]]+)]\((https?://[^)]+)\)""").find(line)
        if (match != null) {
            return match.groupValues[1].trim() to match.groupValues[2].trim()
        }
    }
    return null to fallbackUrl.takeIf { it.isNotBlank() }
}

private fun parseConstraints(body: String, lines: List<String>): List<String> {
    val section = extractSectionBody(body, "### Constraints")
    if (section != null) {
        val bullets = section.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("Only include constraints", ignoreCase = true) }
            .map { it.removePrefix("- ").removePrefix("* ").trim() }
        if (bullets.isNotEmpty()) return bullets
    }
    val single = extractBulletField(lines, "Constraints")
        ?: extractParagraphField(lines, "Constraints")
    if (single != null) {
        val cleaned = cleanMathText(single)
        val parts = if (cleaned.contains(";")) cleaned.split(";") else listOf(cleaned)
        return parts.map { it.trim().removeSuffix(".") }.filter { it.isNotBlank() }
    }
    return emptyList()
}

private data class ExamplesParseResult(
    val examples: List<ParsedExample>,
    val note: String?,
    val heading: String,
)

private fun parseExamples(lines: List<String>, body: String): ExamplesParseResult {
    // Format A: template style (### Example 1 ...)
    val templateMatches = Regex("""(?m)^### Example\s+(\d+)\s*$""").findAll(body).toList()
    if (templateMatches.isNotEmpty()) {
        val parsed = templateMatches.mapIndexed { idx, match ->
            val num = match.groupValues[1].toIntOrNull() ?: (idx + 1)
            val end = if (idx + 1 < templateMatches.size) templateMatches[idx + 1].range.first else body.indexOf("\n## ", match.range.last).takeIf { it > 0 } ?: body.length
            val block = body.substring(match.range.last + 1, end).lines()
            fun field(label: String): String? {
                val start = block.indexOfFirst { it.trim().matches(Regex("(?i)^$label(?:\\s*\\([^)]*\\))?\\s*:?.*")) }
                if (start < 0) return extractBulletField(block, label)
                val first = block[start].trim().replaceFirst(Regex("(?i)^$label(?:\\s*\\([^)]*\\))?\\s*:?\\s*"), "")
                val continuation = block.drop(start + 1).takeWhile {
                    !it.trim().matches(Regex("(?i)^(?:Input|Output|Explanation)(?:\\s*\\([^)]*\\))?\\s*:?.*"))
                }.filter { it.isNotBlank() }
                return (listOf(first).filter { it.isNotBlank() } + continuation).joinToString("\n").trim().takeIf { it.isNotBlank() }
            }
            val input = (field("Input") ?: "").replace("`", "").trim()
            val output = (field("Output") ?: "").replace("`", "").trim()
            val note = extractBulletField(block, "Official explanation / concise paraphrase")
                ?: field("Explanation")
            ParsedExample(num, "Example $num", input, output, note)
        }.filter { it.input.isNotBlank() || it.output.isNotBlank() }
        if (parsed.isNotEmpty()) return ExamplesParseResult(parsed, null, "Official Examples")
    }

    // Format B: Batch 01 style (- **Official examples:** / - **Accessible examples:**)
    val startIdx = lines.indexOfFirst {
        it.trimStart().startsWith("- **Official examples:**") ||
            it.trimStart().startsWith("- **Accessible examples:**")
    }
    if (startIdx < 0) {
        val authored = extractBoldHeadingSection(body, "Example")
        val fenced = authored?.let { Regex("```(?:[^\\n]*)\\n(.*?)```", RegexOption.DOT_MATCHES_ALL).find(it)?.groupValues?.get(1) }
        if (fenced != null) {
            val parts = Regex("(?is)\\bInput(?:\\s*\\([^)]*\\))?:\\s*(.*?)\\bOutput(?:\\s*\\([^)]*\\))?:\\s*(.*)").find(fenced)
            if (parts != null) {
                return ExamplesParseResult(
                    listOf(ParsedExample(1, "Example 1", parts.groupValues[1].trim(), parts.groupValues[2].trim(), isAccessibleLabel = true)),
                    "Example supplied in the imported lesson; official example provenance is unavailable.",
                    "Author-provided Example",
                )
            }
        }
        return ExamplesParseResult(emptyList(), null, "Official Examples")
    }

    val isAccessible = lines[startIdx].contains("Accessible examples")
    val heading = if (isAccessible) "Accessible Examples" else "Official Examples"
    val inlineNote = lines[startIdx].substringAfter(":**").trim().takeIf { it.isNotBlank() }
    val extraNotes = mutableListOf<String>()
    if (inlineNote != null) extraNotes.add(inlineNote)

    val examples = mutableListOf<ParsedExample>()
    for (i in (startIdx + 1) until lines.size) {
        val raw = lines[i]
        val trimmed = raw.trim()
        if (trimmed.isBlank()) break
        if (trimmed.startsWith("- **") || trimmed.startsWith("```") || trimmed.startsWith("**")) break
        if (!trimmed.startsWith("- ")) continue
        val item = trimmed.removePrefix("- ").trim()
        val arrowIdx = item.indexOf("→")
        if (arrowIdx >= 0) {
            val left = item.substring(0, arrowIdx).trim().removeSurrounding("`")
            val right = item.substring(arrowIdx + 1).trim().removeSurrounding("`")
            val num = examples.size + 1
            examples.add(
                ParsedExample(
                    number = num,
                    title = "Example $num",
                    input = left,
                    output = right,
                    isAccessibleLabel = isAccessible,
                )
            )
        } else {
            extraNotes.add(item)
        }
    }
    val combinedNote = extraNotes.joinToString(" ").trim().takeIf { it.isNotBlank() }
    return ExamplesParseResult(examples, combinedNote, heading)
}

private fun parseApproach(
    lines: List<String>,
    body: String,
    draftPattern: String?,
    interfaceNote: String?,
): Pair<String, String> {
    val candidates = listOf(
        "Optimal idea" to "Optimal Idea",
        "Optimal practical idea" to "Optimal Practical Idea",
        "Optimal practical strategy" to "Optimal Practical Strategy",
        "Optimal approach" to "Optimal Approach",
    )
    for ((field, displayTitle) in candidates) {
        val text = extractBulletField(lines, field)
        if (text != null) return displayTitle to text
    }
    val section = extractSectionBody(body, "## 6. Optimal Approach")
    if (section != null) return "Optimal Approach" to section
    val v2Intuition = extractSectionBody(body, "### Intuition & Why It Works")
    val v2Steps = extractSectionBody(body, "### Step-by-step algorithm")
    val v2Full = extractFullLevel2Section(body, "## D. Optimal solution")
        ?.replace(Regex("""```.*?```""", RegexOption.DOT_MATCHES_ALL), "")
        ?.lines()
        ?.map { it.trim() }
        ?.filter { it.isNotBlank() && !it.startsWith("###") && !it.startsWith("- **Complexity:**") }
        ?.joinToString("\n\n")
        ?.trim()
    val optimalSummary = listOfNotNull(v2Intuition, v2Steps?.let { "Algorithm:\n$it" })
        .joinToString("\n\n")
        .ifBlank { v2Full.orEmpty() }
    if (optimalSummary.isNotBlank()) return "Optimal Solution" to optimalSummary
    val pastedApproach = extractBoldBlock(body, "Approach")
    if (pastedApproach != null) return "Optimal Approach" to cleanMathText(pastedApproach)
    val userApproach = extractBoldHeadingSection(body, "Approach")
    if (userApproach != null) return "Optimal Approach" to cleanMathText(userApproach)
    val fallback = listOfNotNull(
        draftPattern?.let { "Pattern: $it." },
        interfaceNote,
    ).joinToString(" ").trim()
    return "Approach" to fallback
}

private fun extractBoldBlock(body: String, label: String): String? {
    val lines = body.lines()
    val prefix = "**$label:**"
    val idx = lines.indexOfFirst { it.trimStart().startsWith(prefix) }
    if (idx < 0) return null
    val collected = mutableListOf<String>()
    val firstLine = lines[idx].substringAfter(prefix).trim()
    if (firstLine.isNotBlank()) collected.add(firstLine)
    for (j in (idx + 1) until lines.size) {
        val trimmed = lines[j].trim()
        if (trimmed.startsWith("**") || trimmed.startsWith("#") || trimmed.startsWith("```") || trimmed == "---") break
        if (trimmed.isNotBlank()) collected.add(trimmed)
    }
    return collected.joinToString("\n").trim().takeIf { it.isNotBlank() }
}

private fun extractBoldHeadingSection(body: String, label: String): String? {
    val heading = Regex("(?im)^\\*\\*$label(?:\\s*[—–-]\\s*([^*]+))?\\*\\*\\s*$")
        .find(body) ?: return null
    val next = Regex("(?m)^\\*\\*[^*]+\\*\\*\\s*$|^###? ").find(body, heading.range.last + 1)
    val prose = body.substring(heading.range.last + 1, next?.range?.first ?: body.length).trim()
    return listOf(heading.groupValues.getOrNull(1)?.trim().orEmpty(), prose)
        .filter { it.isNotBlank() }.joinToString("\n").takeIf { it.isNotBlank() }
}

private fun extractAlgorithmSteps(body: String): List<String> {
    val block = extractBoldBlock(body, "Algorithm")
        ?: extractBoldHeadingSection(body, "Rough Algorithm")
        ?: return emptyList()
    return block.lines()
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { line ->
            line.replace(Regex("""^\d+\.\s+"""), "")
                .removePrefix("- ")
                .trim()
        }
        .map { cleanMathText(it) }
        .filter { it.isNotBlank() }
}

private fun parseWalkthroughs(body: String): List<ParsedWalkthrough> {
    val headingRegex = Regex(
        """(?m)^(?:\*\*Walkthrough(?:\s*[—–-]\s*([^\n*]+))?\*\*|###\s+Example\s+(\d+)\s+walkthrough|\*\*Dry run(?:\s*\(([^)]+)\)|\s*[—–-]\s*([^:\n*]+))?(?::)?\*\*(.*))$""",
        RegexOption.IGNORE_CASE,
    )
    val matches = headingRegex.findAll(body).toList()
    if (matches.isEmpty()) return emptyList()

    val stopRegex = Regex("""(?m)^(?:\*\*(?:Complexity(?: Analysis)?|Edge cases|Validation)(?::)?\*\*|\*Note:|##\s|---)""", RegexOption.IGNORE_CASE)
    return matches.mapIndexed { idx, match ->
        val isDryRun = match.value.trimStart().startsWith("**Dry run", ignoreCase = true)
        val rawTitle = when {
            match.groupValues[1].isNotBlank() -> match.groupValues[1].trim()
            match.groupValues[2].isNotBlank() -> "Example ${match.groupValues[2].trim()}"
            isDryRun -> {
                val paren = match.groupValues[3].trim()
                val dash = match.groupValues[4].trim()
                when {
                    paren.isNotBlank() -> "Dry Run (${paren.replaceFirstChar { it.uppercase() }})"
                    dash.isNotBlank() -> "Dry Run — $dash"
                    else -> "Dry Run"
                }
            }
            else -> "Walkthrough"
        }
        val inlineInput = match.groupValues[5].trim()
            .replace("`", "")
            .trim()
            .removeSuffix(".")
            .trim()
            .takeIf { it.isNotBlank() }
        val exNum = Regex("""(\d+)""").find(rawTitle)?.groupValues?.get(1)?.toIntOrNull()
        val afterHeading = match.range.last + 1
        val nextHeadingStart = if (idx + 1 < matches.size) matches[idx + 1].range.first else body.length
        val stopMatch = stopRegex.find(body, afterHeading)
        val end = minOf(nextHeadingStart, stopMatch?.range?.first ?: body.length)
        val block = body.substring(afterHeading, end).trim()
        parseWalkthroughBlock(exNum, rawTitle, block, inlineInput)
    }
}

private fun parseWalkthroughBlock(
    exampleNumber: Int?,
    title: String,
    block: String,
    inlineInputBanner: String? = null,
): ParsedWalkthrough {
    val rawLines = block.lines()
    var inputBanner: String? = inlineInputBanner
    var resultSummary: String? = null
    val tableLines = mutableListOf<String>()

    data class PendingStep(val description: String, val codeBlock: String? = null)
    val pendingSteps = mutableListOf<PendingStep>()

    var i = 0
    while (i < rawLines.size) {
        val rawLine = rawLines[i]
        val line = rawLine.trim()
        when {
            line.isBlank() -> i++
            line.startsWith("```") -> {
                val codeLines = mutableListOf<String>()
                i++
                while (i < rawLines.size && !rawLines[i].trim().startsWith("```")) {
                    codeLines.add(rawLines[i].trimEnd())
                    i++
                }
                if (i < rawLines.size && rawLines[i].trim().startsWith("```")) i++
                val codeText = codeLines.joinToString("\n").trimEnd()
                if (codeText.isNotBlank()) {
                    val prev = pendingSteps.lastOrNull()
                    if (prev != null && prev.codeBlock == null && prev.description.endsWith(":")) {
                        pendingSteps[pendingSteps.lastIndex] = prev.copy(codeBlock = codeText)
                    } else {
                        pendingSteps.add(PendingStep(description = "Trace output", codeBlock = codeText))
                    }
                }
            }
            line.startsWith("|") -> {
                tableLines.add(line)
                i++
            }
            line.startsWith("Input ", ignoreCase = true) && line.endsWith(":") && inputBanner == null -> {
                inputBanner = line.removeSuffix(":").trim()
                i++
            }
            line.startsWith("Result:", ignoreCase = true) -> {
                val afterColon = line.substringAfter(":").trim()
                if (afterColon.isBlank()) {
                    // Label preceding a fenced code block (e.g. Text Justification)
                    pendingSteps.add(PendingStep(cleanInlineMarkdown(line)))
                } else {
                    resultSummary = cleanInlineMarkdown(line)
                }
                i++
            }
            line.startsWith("- ") -> {
                val content = line.removePrefix("- ").trim()
                val clean = cleanInlineMarkdown(content)
                if (clean.startsWith("Return ", ignoreCase = true) || clean.startsWith("Result:", ignoreCase = true)) {
                    resultSummary = clean
                    pendingSteps.add(PendingStep(clean))
                } else {
                    pendingSteps.add(PendingStep(clean))
                }
                i++
            }
            else -> {
                val clean = cleanInlineMarkdown(line)
                // Check for label-only lines like `Concatenate:` or `Final:` followed by a single value line
                val nextNonBlankIdx = ((i + 1) until rawLines.size).firstOrNull { rawLines[it].trim().isNotBlank() }
                val nextLineTrimmed = nextNonBlankIdx?.let { rawLines[it].trim() }.orEmpty()
                val isStandaloneResultLabel = (clean.equals("Concatenate:", ignoreCase = true) ||
                    clean.equals("Final:", ignoreCase = true) ||
                    clean.equals("Output:", ignoreCase = true)) &&
                    nextNonBlankIdx != null &&
                    !nextLineTrimmed.startsWith("```") &&
                    !nextLineTrimmed.startsWith("-") &&
                    !nextLineTrimmed.startsWith("|")
                when {
                    isStandaloneResultLabel -> {
                        val combined = "$clean ${cleanInlineMarkdown(nextLineTrimmed)}".trim()
                        resultSummary = combined
                        i = nextNonBlankIdx!! + 1
                    }
                    clean.startsWith("Output:", ignoreCase = true) && !nextLineTrimmed.startsWith("```") -> {
                        resultSummary = clean
                        i++
                    }
                    clean.startsWith("Return ", ignoreCase = true) ||
                        clean.startsWith("Answer =", ignoreCase = true) ||
                        clean.startsWith("Master returns", ignoreCase = true) -> {
                        resultSummary = clean
                        i++
                    }
                    else -> {
                        pendingSteps.add(PendingStep(clean))
                        i++
                    }
                }
            }
        }
    }

    val table = parseMarkdownTable(tableLines)
    val steps = if (table != null && pendingSteps.isEmpty()) {
        emptyList()
    } else {
        pendingSteps.mapIndexed { idx, step ->
            ParsedWalkthroughStep(
                stepNumber = idx + 1,
                description = step.description,
                variables = extractVariableSnapshots(step.description),
                codeBlock = step.codeBlock,
            )
        }
    }

    return ParsedWalkthrough(
        exampleNumber = exampleNumber,
        title = title,
        inputBanner = inputBanner,
        table = table,
        steps = steps,
        resultSummary = resultSummary,
    )
}

private fun parseMarkdownTable(tableLines: List<String>): ParsedTraceTable? {
    if (tableLines.size < 3) return null
    val separatorIdx = tableLines.indexOfFirst { line ->
        line.contains("---") && line.trim('|', ' ', ':', '-').isEmpty()
    }
    if (separatorIdx <= 0 || separatorIdx + 1 >= tableLines.size) return null

    fun splitCells(row: String): List<String> =
        row.trim().trim('|').split('|').map { it.trim().replace("`", "") }

    val headers = splitCells(tableLines[separatorIdx - 1])
    val rows = tableLines.drop(separatorIdx + 1).map(::splitCells).filter { it.isNotEmpty() }
    if (headers.isEmpty() || rows.isEmpty()) return null
    return ParsedTraceTable(headers = headers, rows = rows)
}

internal fun extractVariableSnapshots(stepText: String): List<VariableSnapshot> {
    val clean = stepText.replace("`", "")
    val found = LinkedHashMap<String, String>()

    // Matches `name = value` (avoiding equations like `0 - 3 + 1 = 0` or `min(2,2)=2`)
    val eqRegex = Regex("""\b([a-zA-Z_][a-zA-Z0-9_\[\]]*)\s*=\s*("[^"]*"|\[[^\]]*\]|-?\d+|[A-Za-z0-9_]+)""")
    for (m in eqRegex.findAll(clean)) {
        val name = m.groupValues[1]
        val value = m.groupValues[2]
        if (name.lowercase() !in setOf("is", "was", "are", "be", "the")) {
            found[name] = value
        }
    }

    // Matches `var becomes val`
    val becomesRegex = Regex("""\b([a-zA-Z_][a-zA-Z0-9_]*)\s+becomes\s+(-?\d+|"[^"]*"|\[[^\]]*\]|zero|[A-Za-z0-9_]+)""")
    for (m in becomesRegex.findAll(clean)) {
        val name = m.groupValues[1]
        val value = m.groupValues[2]
        if (name !in found && name.lowercase() !in setOf("it", "that", "this", "set", "list", "length")) {
            found[name] = value
        }
    }

    return found.entries.take(4).map { VariableSnapshot(it.key, it.value) }
}

private fun parseComplexity(
    lines: List<String>,
    body: String,
    approachSummary: String,
): ParsedComplexity {
    val raw = extractParagraphField(lines, "Complexity")
        ?: extractBulletField(lines, "Complexity")
        ?: extractSectionBody(body, "## 9. Complexity")
        ?: extractBoldHeadingSection(body, "Complexity Analysis")
        ?: extractBoldHeadingSection(body, "Complexity")
        ?: ""
    if (raw.isBlank()) {
        return ParsedComplexity(
            timeLabel = "Pending",
            spaceLabel = "Pending",
            fullSummary = "Time and space analysis has not been authored for this problem.",
            reasoningBullets = emptyList(),
        )
    }

    val clean = cleanMathText(raw).replace("`", "").trim()
    val bigORegex = """O\((?:[^()]+|\([^()]*\))+\)"""

    val timeMatch = Regex("""\bTime(?:\s+is|\s*:)?\s*($bigORegex)""", RegexOption.IGNORE_CASE).find(clean)
        ?: Regex("""($bigORegex)(?:\s+(?:worst-case|expected(?:/typical)?|amortized)[^,;]*)?\s+time""", RegexOption.IGNORE_CASE).find(clean)
        ?: Regex("""($bigORegex)\s+time\s+and\s+space""", RegexOption.IGNORE_CASE).find(clean)
        ?: Regex("""costs?\s+($bigORegex)\s+time""", RegexOption.IGNORE_CASE).find(clean)

    val timeLabel = when {
        clean.contains("proportional to the generated characters", ignoreCase = true) ||
            clean.contains("time is proportional to the total length", ignoreCase = true) -> "Proportional to L"
        timeMatch != null -> timeMatch.groupValues[1]
        else -> Regex(bigORegex).find(clean)?.value ?: "See derivation"
    }

    val timeQualifier = when {
        clean.contains("worst-case", ignoreCase = true) || clean.contains("worst case", ignoreCase = true) -> "Worst-case"
        clean.contains("expected", ignoreCase = true) -> "Expected / typical"
        clean.contains("amortized", ignoreCase = true) -> "Amortized"
        clean.contains("per", ignoreCase = true) && clean.contains("round", ignoreCase = true) -> "Per minimax round"
        clean.contains("fixed 32-bit", ignoreCase = true) || clean.contains("bounded 32-bit", ignoreCase = true) -> "Fixed 32-bit domain"
        else -> null
    }

    val spaceMatch = Regex("""(?:auxiliary|extra|temporary|working)\s+space(?:\s+is|\s*:)?\s*(?:of\s+)?($bigORegex)""", RegexOption.IGNORE_CASE).find(clean)
        ?: Regex("""\bspace(?:\s+is|\s*:)?\s*(?:of\s+)?($bigORegex)""", RegexOption.IGNORE_CASE).find(clean)
        ?: Regex("""($bigORegex)\s+(?:auxiliary|temporary|output|extra|working|space|storage)""", RegexOption.IGNORE_CASE).find(clean)
        ?: Regex("""($bigORegex)\s+time\s+and\s+space""", RegexOption.IGNORE_CASE).find(clean)
        ?: Regex("""($bigORegex)\s+space""", RegexOption.IGNORE_CASE).find(clean)

    val spaceLabel = when {
        spaceMatch != null -> spaceMatch.groupValues[1]
        clean.contains("output storage is proportional", ignoreCase = true) -> "Output-sized"
        clean.contains("proportional to the generated characters", ignoreCase = true) -> "Proportional to L"
        else -> "See derivation"
    }

    val spaceQualifier = when {
        clean.contains("excluding output", ignoreCase = true) ||
            clean.contains("excluding the output", ignoreCase = true) ||
            clean.contains("excluding the returned string", ignoreCase = true) ||
            clean.contains("excluding the input/output", ignoreCase = true) ||
            clean.contains("excluding the result", ignoreCase = true) -> "Excludes returned output"
        clean.contains("output space", ignoreCase = true) ||
            clean.contains("for the output", ignoreCase = true) ||
            clean.contains("storage for row buffers", ignoreCase = true) ||
            clean.contains("formatted result", ignoreCase = true) -> "Includes output storage"
        clean.contains("concatenated string", ignoreCase = true) -> "Concatenated string"
        clean.contains("candidate and bucket storage", ignoreCase = true) -> "Candidate & bucket storage"
        spaceLabel == "O(1)" -> "Constant extra space"
        else -> null
    }

    val reasoning = mutableListOf<String>()
    clean.split(Regex("""(?<=[.;])\s+""")).map { it.trim() }.filter { it.isNotBlank() }.forEach { reasoning.add(it) }
    if (approachSummary.isNotBlank()) {
        reasoning.add("Algorithmic mechanism: ${approachSummary.trim()}")
    }

    return ParsedComplexity(
        timeLabel = timeLabel,
        timeQualifier = timeQualifier,
        spaceLabel = spaceLabel,
        spaceQualifier = spaceQualifier,
        fullSummary = clean,
        reasoningBullets = reasoning.distinct(),
    )
}

private fun parseEdgeCases(lines: List<String>, body: String): List<String> {
    val raw = extractParagraphField(lines, "Edge cases")
        ?: extractBulletField(lines, "Edge cases")
        ?: return extractBulletListSection(body, "## G. Edge cases").map { it.replace("`", "") }
    val clean = raw.replace("`", "").trim()
    val firstSentenceEnd = clean.indexOf('.')
    val listPart = if (firstSentenceEnd > 0 && firstSentenceEnd < clean.length - 1) {
        clean.substring(0, firstSentenceEnd)
    } else {
        clean.removeSuffix(".")
    }
    val items = listPart.split(Regex("""[,;]\s+""")).map { it.trim() }.filter { it.isNotBlank() }.toMutableList()
    if (firstSentenceEnd > 0 && firstSentenceEnd < clean.length - 1) {
        val tail = clean.substring(firstSentenceEnd + 1).trim()
        if (tail.isNotBlank()) items.add(tail)
    }
    return items
}

private fun buildKeyOperations(
    approachSummary: String,
    interfaceNote: String?,
    edgeCases: List<String>,
): List<String> {
    val ops = mutableListOf<String>()
    if (approachSummary.isNotBlank()) {
        approachSummary.split(Regex("""(?<=\.)\s+"""))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { ops.add(it) }
    }
    if (!interfaceNote.isNullOrBlank()) {
        ops.add("Interface detail: $interfaceNote")
    }
    if (edgeCases.isNotEmpty()) {
        ops.add("Handled boundaries: ${edgeCases.take(3).joinToString("; ")}.")
    }
    return ops
}

internal fun parseCppSignature(code: String): CppSignatureInfo? {
    if (code.isBlank()) return null
    val uncommented = code
        .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("""//.*"""), "")
    val publicBody = uncommented.substringAfter("public:", uncommented)
    val methodRegex = Regex("""(?m)^\s*(?:virtual\s+|static\s+|inline\s+)?([a-zA-Z_][\w:<>\s*&]+?)\s+([a-zA-Z_]\w*)\s*\(([^)]*)\)\s*(?:const\s*)?(?:override\s*)?\{""")
    val match = methodRegex.findAll(publicBody).firstOrNull { cand ->
        val ret = cand.groupValues[1].trim()
        ret !in setOf("if", "for", "while", "switch", "return", "else")
    }
    if (match != null) {
        val ret = match.groupValues[1].replace(Regex("""\s+"""), " ").trim()
        val name = match.groupValues[2].trim()
        val rawParams = match.groupValues[3].replace(Regex("""\s+"""), " ").trim()
        val params = if (rawParams.isBlank()) emptyList() else splitTopLevelCommas(rawParams)
        return CppSignatureInfo(returnType = ret, methodName = name, parameters = params)
    }
    val ctorMatch = Regex("""(?m)^\s*([A-Z]\w*)\s*\(([^)]*)\)""").find(publicBody) ?: return null
    val name = ctorMatch.groupValues[1].trim()
    val rawParams = ctorMatch.groupValues[2].replace(Regex("""\s+"""), " ").trim()
    val params = if (rawParams.isBlank()) emptyList() else splitTopLevelCommas(rawParams)
    return CppSignatureInfo(returnType = name, methodName = name, parameters = params)
}

private fun splitTopLevelCommas(s: String): List<String> {
    val out = mutableListOf<String>()
    var depth = 0
    var start = 0
    for (i in s.indices) {
        when (s[i]) {
            '<', '(' -> depth++
            '>', ')' -> if (depth > 0) depth--
            ',' -> if (depth == 0) {
                out.add(s.substring(start, i).trim())
                start = i + 1
            }
        }
    }
    val tail = s.substring(start).trim()
    if (tail.isNotBlank()) out.add(tail)
    return out
}
