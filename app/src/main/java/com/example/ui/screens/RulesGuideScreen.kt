package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightGold
import com.example.ui.theme.EmeraldCardSurface
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldTable
import com.example.ui.theme.TextMutedOnDark
import com.example.ui.theme.TextOnDark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesGuideScreen(onBack: () -> Unit) {
    Scaffold(
        containerColor = EmeraldDeep,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "29 & 32 Rules",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BrightGold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("rules_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = TextOnDark
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = EmeraldDeep)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(EmeraldDeep, EmeraldTable)))
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    RuleSectionCard(
                        title = "Standard 29 (4 Players)",
                        bullets = listOf(
                            "2 opposing teams of 2 (Seats 1 & 3 vs Seats 2 & 4).",
                            "32-card deck: J, 9, A, 10, K, Q, 8, 7 in each suit.",
                            "Minimum opening bid is 16 (up to 29).",
                            "Deal Phase 1: 4 cards dealt to each player -> Phase 1 bid for hidden trump.",
                            "Deal Phase 2: 4 more cards dealt (8 total) -> Final bidding & Double/Redouble.",
                            "Card Points: J = 3, 9 = 2, A = 1, 10 = 1, others = 0 (28 + 1 last trick = 29)."
                        )
                    )
                }

                item {
                    RuleSectionCard(
                        title = "Expanded 32 (6 Players)",
                        bullets = listOf(
                            "2 opposing teams of 3 (Alternating seats around the table).",
                            "36-card deck: J, 9, A, 10, 8, K, Q, 7, 5 in each suit (6s are left out and always used as match score counters).",
                            "Minimum opening bid is 20 (up to 32).",
                            "Deal Phase 1: 4 cards dealt to each player -> Phase 1 bid for color (trump).",
                            "Deal Phase 2: 2 more cards dealt (6 total per player) -> Final bidding round.",
                            "Card Points: J = 3, 9 = 2, A = 1, 10 = 1, 8 = 1 (4 x 8 = 32 points total).",
                            "Rank Order: J > 9 > A > 10 > 8 > K > Q > 7 > 5 (8 sits right below 10!)."
                        )
                    )
                }

                item {
                    RuleSectionCard(
                        title = "Hidden Trump & Pair Bonus",
                        bullets = listOf(
                            "The declarer's chosen trump suit stays hidden until a player cannot follow the led suit and taps Reveal Trump.",
                            "Once revealed, trumps beat all non-trump suits in trick resolution.",
                            "Pair (Marriage) Bonus: Holding K + Q of the trump suit when trump is revealed shifts the bid target by 4 points."
                        )
                    )
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Quick Point Chart",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrightGold
                            )
                            PointRow("Jack (J)", "3 pts", "Highest rank")
                            PointRow("Nine (9)", "2 pts", "2nd highest")
                            PointRow("Ace (A)", "1 pt", "3rd highest")
                            PointRow("Ten (10)", "1 pt", "4th highest")
                            PointRow("Eight (8)", "1 pt (32) / 0 pt (29)", "5th rank in 32 mode")
                            PointRow("K, Q, 7, 5", "0 pts", "6s reserved for scoring")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleSectionCard(title: String, bullets: List<String>) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = EmeraldCardSurface),
        border = BorderStroke(1.dp, EmeraldHighlight)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = BrightGold
            )
            bullets.forEach { bullet ->
                Text(
                    text = "• $bullet",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextOnDark
                )
            }
        }
    }
}

@Composable
private fun PointRow(rank: String, pts: String, note: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = EmeraldDeep.copy(alpha = 0.7f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = rank, style = MaterialTheme.typography.titleSmall, color = TextOnDark)
            Text(text = pts, style = MaterialTheme.typography.labelMedium, color = BrightGold)
            Text(text = note, style = MaterialTheme.typography.bodySmall, color = TextMutedOnDark)
        }
    }
}
