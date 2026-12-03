package io.github.boulea7.lampletters.core.rules

import io.github.boulea7.lampletters.core.model.Letter
import io.github.boulea7.lampletters.core.model.LetterKind

/**
 * Public-domain gate for bundled classic letters (SPEC 7.3). The v1 content
 * set only uses Chinese celebrity letters whose authors died more than 50
 * years ago; this encodes the copyright-term arithmetic and the structural
 * compliance checks the content task must pass before a seed letter ships.
 */
object CopyrightRules {
    /**
     * PRC Copyright Law (2020 amendment), Article 23: property rights of a
     * natural-person work last for the author's life plus 50 years, expiring on
     * 31 December of the 50th year after death. The work enters the public
     * domain on 1 January of `deathYear + 51`.
     *
     * Examples locked by SPEC 7.3: Fu Lei (d. 1966) -> PD from 2017;
     * Zhu Shenghao (d. 1944) -> PD from 1995; Lin Juemin (d. 1911) -> PD from 1962.
     */
    fun publicDomainFromYear(deathYear: Int): Int = deathYear + 51

    fun isPublicDomainByDeath(deathYear: Int, asOfYear: Int): Boolean =
        asOfYear >= publicDomainFromYear(deathYear)
}

/** Result of validating one seed letter against the content compliance gate. */
data class SeedComplianceReport(
    val letterId: String,
    val accepted: Boolean,
    val problems: List<String>,
)

/**
 * Structural checks for a seed fragment. The legal-term review (specific
 * edition, verbatim text, PD basis wording) is locked by the content task in
 * `docs/LETTER_SOURCES.md`; this gate enforces the machine-checkable parts:
 * correct kind, complete provenance fields, and the 150-500 character short
 * fragment length (whitespace excluded).
 */
object SeedLetterGate {
    const val MIN_FRAGMENT_CHARS = 150
    const val MAX_FRAGMENT_CHARS = 500

    fun validate(letter: Letter): SeedComplianceReport {
        val problems = mutableListOf<String>()
        if (letter.kind != LetterKind.SEED_CLASSIC) {
            problems += "seed letter ${letter.id} must have kind SEED_CLASSIC"
        }
        val source = letter.source
        if (source == null) {
            problems += "seed letter ${letter.id} is missing LetterSource"
        } else {
            requireNonBlank(source.work, "work", letter.id, problems)
            requireNonBlank(source.author, "author", letter.id, problems)
            requireNonBlank(source.letterDate, "letterDate", letter.id, problems)
            requireNonBlank(source.edition, "edition", letter.id, problems)
            requireNonBlank(source.attributionLine, "attributionLine", letter.id, problems)
            requireNonBlank(source.pdBasis, "pdBasis", letter.id, problems)
        }
        val charCount = letter.body.count { !it.isWhitespace() }
        if (charCount < MIN_FRAGMENT_CHARS || charCount > MAX_FRAGMENT_CHARS) {
            problems += "seed letter ${letter.id} fragment length $charCount chars outside " +
                "[$MIN_FRAGMENT_CHARS, $MAX_FRAGMENT_CHARS]"
        }
        if (LetterRules.splitParagraphs(letter.body).isEmpty()) {
            problems += "seed letter ${letter.id} has no readable paragraphs"
        }
        return SeedComplianceReport(letter.id, problems.isEmpty(), problems)
    }

    fun validateAll(letters: List<Letter>): List<SeedComplianceReport> = letters.map(::validate)

    private fun requireNonBlank(value: String, field: String, letterId: String, problems: MutableList<String>) {
        if (value.isBlank()) problems += "seed letter $letterId source.$field is blank"
    }
}
