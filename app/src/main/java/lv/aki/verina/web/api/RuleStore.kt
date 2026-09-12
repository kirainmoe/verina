package lv.aki.verina.web.api

interface RuleStore {
    suspend fun list(): List<RuleDto>
    suspend fun get(id: Long): RuleDto?
    suspend fun create(rule: RuleDto): RuleDto
    suspend fun update(id: Long, rule: RuleDto): RuleDto?
    suspend fun setEnabled(id: Long, enabled: Boolean): RuleDto?
    suspend fun delete(id: Long): Boolean
}
