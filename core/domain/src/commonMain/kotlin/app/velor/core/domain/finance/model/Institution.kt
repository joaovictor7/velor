package app.velor.core.domain.finance.model

data class Institution(
    val ispb: String,
    val code: Int?,
    val name: String,
    val fullName: String,
    val logoUrl: String?,
)

sealed interface InstitutionCatalog {
    data object Unavailable : InstitutionCatalog

    data class Available(val institutions: List<Institution>) : InstitutionCatalog
}

fun InstitutionCatalog.byIspb(): Map<String, Institution> = when (this) {
    InstitutionCatalog.Unavailable -> emptyMap()
    is InstitutionCatalog.Available -> institutions.associateBy { it.ispb }
}

fun InstitutionCatalog.logosByIspb(): Map<String, String> = byIspb().mapNotNull { (ispb, institution) ->
    institution.logoUrl?.let { ispb to it }
}.toMap()
