package com.algoforge.dsa

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

enum class CppTokenKind {
    WHITESPACE,
    COMMENT,
    PREPROCESSOR,
    STRING,
    CHAR,
    NUMBER,
    KEYWORD,
    TYPE_OR_CONSTANT,
    FUNCTION,
    PROPERTY,
    PUNCTUATION,
    IDENTIFIER,
}

data class CppToken(
    val start: Int,
    val end: Int,
    val kind: CppTokenKind,
)

private val CPP_KEYWORDS = setOf(
    "alignas", "alignof", "and", "and_eq", "asm", "auto", "bitand", "bitor", "bool", "break",
    "case", "catch", "char", "char16_t", "char32_t", "class", "compl", "const", "constexpr",
    "const_cast", "continue", "decltype", "default", "delete", "do", "double", "dynamic_cast",
    "else", "enum", "explicit", "export", "extern", "false", "final", "float", "for", "friend",
    "goto", "if", "inline", "int", "long", "mutable", "namespace", "new", "noexcept", "not",
    "not_eq", "nullptr", "operator", "or", "or_eq", "override", "private", "protected", "public",
    "register", "reinterpret_cast", "return", "short", "signed", "sizeof", "static",
    "static_assert", "static_cast", "struct", "switch", "template", "this", "thread_local",
    "throw", "true", "try", "typedef", "typeid", "typename", "union", "unsigned", "using",
    "virtual", "void", "volatile", "wchar_t", "while", "xor", "xor_eq"
)

private val CPP_STL_TYPES_AND_CONSTANTS = setOf(
    "std", "string", "wstring", "string_view", "vector", "pair", "tuple", "array", "map",
    "unordered_map", "multimap", "set", "unordered_set", "multiset", "queue", "priority_queue",
    "stack", "deque", "list", "forward_list", "bitset", "optional", "variant", "any",
    "istringstream", "ostringstream", "stringstream", "size_t", "ptrdiff_t", "int8_t", "int16_t",
    "int32_t", "int64_t", "uint8_t", "uint16_t", "uint32_t", "uint64_t", "INT_MAX", "INT_MIN",
    "LLONG_MAX", "LLONG_MIN", "LONG_MAX", "LONG_MIN", "UINT_MAX", "SIZE_MAX", "NULL", "npos",
    "Master", "ListNode", "TreeNode", "Node", "Solution"
)

fun tokenizeCpp17(code: String): List<CppToken> {
    val tokens = ArrayList<CppToken>(code.length / 3 + 8)
    val n = code.length
    var i = 0
    var atLineStart = true
    var prevSignificantKind: CppTokenKind? = null
    var prevSignificantText = ""

    while (i < n) {
        val c = code[i]
        when {
            c == '\n' -> {
                tokens.add(CppToken(i, i + 1, CppTokenKind.WHITESPACE))
                i++
                atLineStart = true
            }
            c.isWhitespace() -> {
                val start = i
                while (i < n && code[i] != '\n' && code[i].isWhitespace()) i++
                tokens.add(CppToken(start, i, CppTokenKind.WHITESPACE))
            }
            c == '/' && i + 1 < n && code[i + 1] == '/' -> {
                val start = i
                i += 2
                while (i < n && code[i] != '\n') i++
                tokens.add(CppToken(start, i, CppTokenKind.COMMENT))
                atLineStart = false
            }
            c == '/' && i + 1 < n && code[i + 1] == '*' -> {
                val start = i
                i += 2
                while (i + 1 < n && !(code[i] == '*' && code[i + 1] == '/')) i++
                i = if (i + 1 < n) i + 2 else n
                tokens.add(CppToken(start, i, CppTokenKind.COMMENT))
                atLineStart = false
            }
            c == '#' && atLineStart -> {
                val start = i
                while (i < n && code[i] != '\n') {
                    if (code[i] == '\\' && i + 1 < n && code[i + 1] == '\n') i += 2 else i++
                }
                tokens.add(CppToken(start, i, CppTokenKind.PREPROCESSOR))
                atLineStart = false
            }
            c == '"' -> {
                val start = i++
                while (i < n && code[i] != '\n') {
                    if (code[i] == '\\' && i + 1 < n) {
                        i += 2
                    } else if (code[i] == '"') {
                        i++
                        break
                    } else {
                        i++
                    }
                }
                tokens.add(CppToken(start, i, CppTokenKind.STRING))
                prevSignificantKind = CppTokenKind.STRING
                prevSignificantText = ""
                atLineStart = false
            }
            c == '\'' -> {
                val start = i++
                while (i < n && code[i] != '\n') {
                    if (code[i] == '\\' && i + 1 < n) {
                        i += 2
                    } else if (code[i] == '\'') {
                        i++
                        break
                    } else {
                        i++
                    }
                }
                tokens.add(CppToken(start, i, CppTokenKind.CHAR))
                prevSignificantKind = CppTokenKind.CHAR
                prevSignificantText = ""
                atLineStart = false
            }
            c.isDigit() || (c == '.' && i + 1 < n && code[i + 1].isDigit()) -> {
                val start = i
                if (c == '0' && i + 1 < n && (code[i + 1] == 'x' || code[i + 1] == 'X' || code[i + 1] == 'b' || code[i + 1] == 'B')) {
                    i += 2
                    while (i < n && (code[i].isLetterOrDigit() || code[i] == '\'' || code[i] == '_')) i++
                } else {
                    while (i < n && (code[i].isDigit() || code[i] == '\'' || code[i] == '.')) i++
                    if (i < n && (code[i] == 'e' || code[i] == 'E')) {
                        i++
                        if (i < n && (code[i] == '+' || code[i] == '-')) i++
                        while (i < n && code[i].isDigit()) i++
                    }
                    while (i < n && (code[i] == 'u' || code[i] == 'U' || code[i] == 'l' || code[i] == 'L' || code[i] == 'f' || code[i] == 'F')) i++
                }
                tokens.add(CppToken(start, i, CppTokenKind.NUMBER))
                prevSignificantKind = CppTokenKind.NUMBER
                prevSignificantText = ""
                atLineStart = false
            }
            c.isLetter() || c == '_' -> {
                val start = i
                i++
                while (i < n && (code[i].isLetterOrDigit() || code[i] == '_')) i++
                val word = code.substring(start, i)
                var lookahead = i
                while (lookahead < n && code[lookahead] == ' ') lookahead++
                val followedByParen = lookahead < n && code[lookahead] == '('
                val afterMemberAccess = prevSignificantKind == CppTokenKind.PUNCTUATION &&
                    (prevSignificantText == "." || prevSignificantText == "->")

                val kind = when {
                    word in CPP_KEYWORDS -> CppTokenKind.KEYWORD
                    word in CPP_STL_TYPES_AND_CONSTANTS -> CppTokenKind.TYPE_OR_CONSTANT
                    followedByParen -> CppTokenKind.FUNCTION
                    afterMemberAccess -> CppTokenKind.PROPERTY
                    word.length > 1 && word.all { it.isUpperCase() || it == '_' || it.isDigit() } -> CppTokenKind.TYPE_OR_CONSTANT
                    else -> CppTokenKind.IDENTIFIER
                }
                tokens.add(CppToken(start, i, kind))
                prevSignificantKind = kind
                prevSignificantText = word
                atLineStart = false
            }
            else -> {
                val start = i
                val twoChar = if (i + 1 < n) code.substring(i, i + 2) else ""
                i += if (twoChar in setOf("::", "->", "<<", ">>", "<=", ">=", "==", "!=", "&&", "||", "++", "--", "+=", "-=", "*=", "/=", "%=")) 2 else 1
                val punc = code.substring(start, i)
                tokens.add(CppToken(start, i, CppTokenKind.PUNCTUATION))
                prevSignificantKind = CppTokenKind.PUNCTUATION
                prevSignificantText = punc
                atLineStart = false
            }
        }
    }
    return tokens
}

fun highlightCpp17(code: String, palette: RaySyntaxPalette): AnnotatedString {
    val tokens = tokenizeCpp17(code)
    return buildAnnotatedString {
        append(code)
        for (token in tokens) {
            val style = when (token.kind) {
                CppTokenKind.WHITESPACE -> null
                CppTokenKind.COMMENT -> SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic)
                CppTokenKind.PREPROCESSOR -> SpanStyle(color = palette.keyword, fontWeight = FontWeight.Medium)
                CppTokenKind.STRING, CppTokenKind.CHAR -> SpanStyle(color = palette.stringLiteral)
                CppTokenKind.NUMBER -> SpanStyle(color = palette.numberLiteral)
                CppTokenKind.KEYWORD -> SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold)
                CppTokenKind.TYPE_OR_CONSTANT -> SpanStyle(color = palette.typeAndConstant)
                CppTokenKind.FUNCTION -> SpanStyle(color = palette.function, fontWeight = FontWeight.Medium)
                CppTokenKind.PROPERTY -> SpanStyle(color = palette.property)
                CppTokenKind.PUNCTUATION -> SpanStyle(color = palette.punctuation)
                CppTokenKind.IDENTIFIER -> SpanStyle(color = palette.foreground)
            }
            if (style != null) {
                addStyle(style, token.start, token.end)
            }
        }
    }
}
