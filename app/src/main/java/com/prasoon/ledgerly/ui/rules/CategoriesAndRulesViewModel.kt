package com.prasoon.ledgerly.ui.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.prasoon.ledgerly.domain.enums.CategoryRepository
import com.prasoon.ledgerly.domain.enums.MerchantRuleRepository
import com.prasoon.ledgerly.domain.model.Category
import com.prasoon.ledgerly.domain.model.MerchantRule
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RuleEditorState(
    val ruleId: Long = 0L,
    val merchantName: String = "",
    val merchantVpa: String = "",
    val categoryId: Long? = null,
    val isActive: Boolean = true,
    val validationError: String? = null
) {
    val isEditing: Boolean get() = ruleId != 0L
}

sealed interface CategoriesAndRulesUiState {
    data object Loading : CategoriesAndRulesUiState
    data object Empty : CategoriesAndRulesUiState
    data class Error(val message: String) : CategoriesAndRulesUiState
    data class Content(
        val rules: List<MerchantRule>,
        val categories: List<Category>,
        val categoriesById: Map<Long, Category>,
        val editorState: RuleEditorState? = null,
        val showCategoryPicker: Boolean = false,
        val snackbarMessage: String? = null
    ) : CategoriesAndRulesUiState
}

private data class RulesLocalState(
    val editorState: RuleEditorState? = null,
    val showCategoryPicker: Boolean = false,
    val snackbarMessage: String? = null
)

@HiltViewModel
class CategoriesAndRulesViewModel @Inject constructor(
    private val merchantRuleRepository: MerchantRuleRepository,
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    private val localState = MutableStateFlow(RulesLocalState())

    init {
        viewModelScope.launch {
            categoryRepository.initializeDefaults()
        }
    }

    val uiState: StateFlow<CategoriesAndRulesUiState> = combine(
        merchantRuleRepository.getAll(),
        categoryRepository.observeAll(),
        localState
    ) { rules, categories, local ->
        if (rules.isEmpty() && local.editorState == null) {
            CategoriesAndRulesUiState.Empty
        } else {
            val resolvedEditor = local.editorState?.let { editor ->
                if (editor.categoryId == null && categories.isNotEmpty()) {
                    editor.copy(categoryId = categories.first().id)
                } else {
                    editor
                }
            }
            CategoriesAndRulesUiState.Content(
                rules = rules,
                categories = categories,
                categoriesById = categories.associateBy { it.id },
                editorState = resolvedEditor,
                showCategoryPicker = local.showCategoryPicker,
                snackbarMessage = local.snackbarMessage
            )
        }
    }
        .catch { throwable ->
            emit(
                CategoriesAndRulesUiState.Error(
                    throwable.message ?: "Unable to load categories and rules"
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CategoriesAndRulesUiState.Loading
        )

    fun onOpenAddRule() {
        val defaultCategoryId = (uiState.value as? CategoriesAndRulesUiState.Content)
            ?.categories?.firstOrNull()?.id
        localState.update {
            it.copy(
                editorState = RuleEditorState(categoryId = defaultCategoryId),
                showCategoryPicker = false
            )
        }
    }

    fun onOpenEditRule(rule: MerchantRule) {
        localState.update {
            it.copy(
                editorState = RuleEditorState(
                    ruleId = rule.id,
                    merchantName = rule.merchantName,
                    merchantVpa = rule.merchantVpa.orEmpty(),
                    categoryId = rule.categoryId,
                    isActive = rule.isActive
                ),
                showCategoryPicker = false
            )
        }
    }

    fun onDismissEditor() {
        localState.update { it.copy(editorState = null, showCategoryPicker = false) }
    }

    fun onEditorMerchantNameChanged(name: String) {
        localState.update { state ->
            state.copy(
                editorState = state.editorState?.copy(
                    merchantName = name,
                    validationError = null
                )
            )
        }
    }

    fun onEditorMerchantVpaChanged(vpa: String) {
        localState.update { state ->
            state.copy(
                editorState = state.editorState?.copy(merchantVpa = vpa)
            )
        }
    }

    fun onOpenCategoryPicker() {
        localState.update { it.copy(showCategoryPicker = true) }
    }

    fun onDismissCategoryPicker() {
        localState.update { it.copy(showCategoryPicker = false) }
    }

    fun onEditorCategorySelected(category: Category) {
        localState.update { state ->
            state.copy(
                editorState = state.editorState?.copy(
                    categoryId = category.id,
                    validationError = null
                ),
                showCategoryPicker = false
            )
        }
    }

    fun onSaveRule() {
        val editor = (uiState.value as? CategoriesAndRulesUiState.Content)?.editorState
            ?: localState.value.editorState
            ?: return
        val trimmedName = editor.merchantName.trim()
        if (trimmedName.isEmpty()) {
            localState.update {
                it.copy(editorState = editor.copy(validationError = "Enter a merchant name"))
            }
            return
        }
        val categoryId = editor.categoryId ?: run {
            localState.update {
                it.copy(editorState = editor.copy(validationError = "Choose a category"))
            }
            return
        }

        val trimmedVpa = editor.merchantVpa.trim().ifEmpty { null }
        val now = System.currentTimeMillis()

        viewModelScope.launch {
            if (editor.isEditing) {
                val existing = merchantRuleRepository.getById(editor.ruleId)
                val updated = (existing ?: MerchantRule(
                    id = editor.ruleId,
                    merchantName = trimmedName,
                    categoryId = categoryId
                )).copy(
                    merchantName = trimmedName,
                    merchantVpa = trimmedVpa,
                    categoryId = categoryId,
                    isActive = editor.isActive,
                    updatedAt = now
                )
                merchantRuleRepository.update(updated)
                localState.update {
                    it.copy(
                        editorState = null,
                        showCategoryPicker = false,
                        snackbarMessage = "Rule updated for $trimmedName"
                    )
                }
            } else {
                merchantRuleRepository.insert(
                    MerchantRule(
                        merchantName = trimmedName,
                        merchantVpa = trimmedVpa,
                        categoryId = categoryId,
                        isActive = editor.isActive,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                localState.update {
                    it.copy(
                        editorState = null,
                        showCategoryPicker = false,
                        snackbarMessage = "Rule saved for $trimmedName"
                    )
                }
            }
        }
    }

    fun onDeleteRule(rule: MerchantRule) {
        viewModelScope.launch {
            merchantRuleRepository.delete(rule.id)
            localState.update {
                it.copy(snackbarMessage = "Deleted rule for ${rule.merchantName}")
            }
        }
    }

    fun onToggleRuleActive(rule: MerchantRule) {
        viewModelScope.launch {
            merchantRuleRepository.update(
                rule.copy(
                    isActive = !rule.isActive,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun onSnackbarShown() {
        localState.update { it.copy(snackbarMessage = null) }
    }
}
