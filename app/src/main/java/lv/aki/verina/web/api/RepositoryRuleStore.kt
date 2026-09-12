package lv.aki.verina.web.api

import lv.aki.verina.data.db.ActionEntity
import lv.aki.verina.data.db.RuleEntity
import lv.aki.verina.data.db.RuleWithActions
import lv.aki.verina.data.repository.RuleRepository

class RepositoryRuleStore(private val repository: RuleRepository) : RuleStore {
    override suspend fun list(): List<RuleDto> =
        repository.getAllRulesWithActionsOnce().map { it.toDto() }

    override suspend fun get(id: Long): RuleDto? =
        repository.getRuleWithActions(id)?.toDto()

    override suspend fun create(rule: RuleDto): RuleDto {
        val entity = rule.toEntity(id = 0, createdAt = System.currentTimeMillis())
        val id = repository.saveRuleWithActions(
            entity,
            rule.actions.mapIndexed { index, action -> action.toEntity(0, index) }
        )
        return repository.getRuleWithActions(id)?.toDto()
            ?: error("Created rule could not be loaded")
    }

    override suspend fun update(id: Long, rule: RuleDto): RuleDto? {
        val existing = repository.getRuleWithActions(id) ?: return null
        repository.saveRuleWithActions(
            rule.toEntity(id = id, createdAt = existing.rule.createdAt),
            rule.actions.mapIndexed { index, action -> action.toEntity(id, index) }
        )
        return repository.getRuleWithActions(id)?.toDto()
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean): RuleDto? {
        repository.getRuleWithActions(id) ?: return null
        repository.setRuleEnabled(id, enabled)
        return repository.getRuleWithActions(id)?.toDto()
    }

    override suspend fun delete(id: Long): Boolean {
        val existing = repository.getRuleWithActions(id) ?: return false
        repository.deleteRule(existing.rule)
        return true
    }

    private fun RuleDto.toEntity(id: Long, createdAt: Long) = RuleEntity(
        id = id,
        name = name.trim(),
        eventType = eventType,
        enabled = enabled,
        createdAt = createdAt,
        eventConfig = eventConfig
    )

    private fun ActionDto.toEntity(ruleId: Long, index: Int) = ActionEntity(
        id = 0,
        ruleId = ruleId,
        actionType = type,
        httpMethod = method,
        url = url.trim(),
        headers = headers,
        body = body,
        order = index,
        actionConfig = actionConfig
    )

    private fun RuleWithActions.toDto() = RuleDto(
        id = rule.id,
        name = rule.name,
        eventType = rule.eventType,
        enabled = rule.enabled,
        createdAt = rule.createdAt,
        eventConfig = rule.eventConfig,
        actions = actions.sortedBy { it.order }.map { action ->
            ActionDto(
                id = action.id,
                type = action.actionType,
                method = action.httpMethod,
                url = action.url,
                headers = action.headers,
                body = action.body,
                order = action.order,
                actionConfig = action.actionConfig
            )
        }
    )
}
