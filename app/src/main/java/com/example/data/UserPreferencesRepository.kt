package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.AiDifficulty
import com.example.game.AvatarCatalog
import com.example.game.CardBackDesign
import com.example.game.MatchConfig
import com.example.game.RuleSet
import com.example.game.TableFeltTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "royal29_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val RULE_SET = stringPreferencesKey("rule_set")
        val TARGET_POINTS = intPreferencesKey("target_points")
        val PAIR_BONUS = booleanPreferencesKey("pair_bonus")
        val AI_DIFFICULTY = stringPreferencesKey("ai_difficulty")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val CARD_BACK_DESIGN = stringPreferencesKey("card_back_design")
        val TABLE_FELT_THEME = stringPreferencesKey("table_felt_theme")
        val AVATAR_ID = stringPreferencesKey("avatar_id")
    }

    val matchConfigFlow: Flow<MatchConfig> = context.dataStore.data.map { prefs ->
        val ruleSet = RuleSet.entries.firstOrNull { it.name == prefs[Keys.RULE_SET] }
            ?: RuleSet.STANDARD_29
        val aiDifficulty = AiDifficulty.entries.firstOrNull { it.name == prefs[Keys.AI_DIFFICULTY] }
            ?: AiDifficulty.SHARP
        val cardBack = CardBackDesign.entries.firstOrNull { it.name == prefs[Keys.CARD_BACK_DESIGN] }
            ?: CardBackDesign.EMERALD_LATTICE
        val feltTheme = TableFeltTheme.entries.firstOrNull { it.name == prefs[Keys.TABLE_FELT_THEME] }
            ?: TableFeltTheme.EMERALD_BAIZE
        val avatarId = AvatarCatalog.sanitizeId(prefs[Keys.AVATAR_ID])
        MatchConfig(
            ruleSet = ruleSet,
            targetMatchPoints = prefs[Keys.TARGET_POINTS] ?: 6,
            pairBonusEnabled = prefs[Keys.PAIR_BONUS] ?: true,
            aiDifficulty = aiDifficulty,
            playerName = prefs[Keys.PLAYER_NAME] ?: "Player 1",
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            cardBackDesign = cardBack,
            tableFeltTheme = feltTheme,
            avatarId = avatarId
        )
    }

    suspend fun saveConfig(config: MatchConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PLAYER_NAME] = config.playerName.trim().ifBlank { "Player 1" }
            prefs[Keys.RULE_SET] = config.ruleSet.name
            prefs[Keys.TARGET_POINTS] = config.targetMatchPoints
            prefs[Keys.PAIR_BONUS] = config.pairBonusEnabled
            prefs[Keys.AI_DIFFICULTY] = config.aiDifficulty.name
            prefs[Keys.SOUND_ENABLED] = config.soundEnabled
            prefs[Keys.CARD_BACK_DESIGN] = config.cardBackDesign.name
            prefs[Keys.TABLE_FELT_THEME] = config.tableFeltTheme.name
            prefs[Keys.AVATAR_ID] = AvatarCatalog.sanitizeId(config.avatarId)
        }
    }
}
