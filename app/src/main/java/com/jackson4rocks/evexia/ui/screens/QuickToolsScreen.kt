package com.jackson4rocks.evexia.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jackson4rocks.evexia.ui.components.GlassSurface
import com.jackson4rocks.evexia.ui.components.Icon
import com.jackson4rocks.evexia.ui.components.BottomContentPadding
import com.jackson4rocks.evexia.ui.components.PagePadding
import com.jackson4rocks.evexia.ui.components.ScreenHeader
import com.jackson4rocks.evexia.ui.theme.DF

private data class QuickTool(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val color: Color,
    val onClick: () -> Unit,
)

@Composable
fun QuickToolsScreen(
    onBack: () -> Unit,
    onFlowAi: () -> Unit,
    onScan: () -> Unit,
    onStudio: () -> Unit,
    onPrint: () -> Unit,
    onAddTask: () -> Unit,
    onAddNote: () -> Unit,
    onAddSubject: () -> Unit,
    onAddClass: () -> Unit,
    onFocus: () -> Unit,
    onReview: () -> Unit,
    onStudy: () -> Unit,
    onLibrary: () -> Unit,
    onSearch: () -> Unit,
    onAcademics: () -> Unit,
) {
    val colors = DF.colors
    val type = DF.type
    val tools = listOf(
        QuickTool("Evexia AI", "Ask or summarise", Icons.Outlined.AutoAwesome, colors.accentInk, onFlowAi),
        QuickTool("Focus", "Pomodoro and study time", Icons.Outlined.Timer, colors.accentInk, onFocus),
        QuickTool("Review", "Due flashcards", Icons.Outlined.History, colors.accentInk, onReview),
        QuickTool("Study", "Notes and flashcards", Icons.Outlined.AutoStories, colors.accentInk, onStudy),
        QuickTool("Library", "Files and saved links", Icons.Outlined.FolderOpen, colors.accentInk, onLibrary),
        QuickTool("Search", "Find anything in Evexia", Icons.Outlined.Search, colors.accentInk, onSearch),
        QuickTool("Academics", "Attendance and results", Icons.Outlined.Assessment, colors.accentInk, onAcademics),
        QuickTool("Scan", "Paper to PDF", Icons.Outlined.CameraAlt, colors.accentInk, onScan),
        QuickTool("Studio", "PDF tools", Icons.Outlined.PictureAsPdf, Color(0xFF8E7BEF), onStudio),
        QuickTool("Print", "Paper or PDF", Icons.Outlined.Print, Color(0xFF5D8E83), onPrint),
        QuickTool("Task", "Create a to-do", Icons.Outlined.CheckCircle, Color(0xFFD9825D), onAddTask),
        QuickTool("Note", "Capture a thought", Icons.Outlined.NoteAlt, Color(0xFF5F9CC9), onAddNote),
        QuickTool("Subject", "Create a folder", Icons.Outlined.FolderOpen, Color(0xFF4E9273), onAddSubject),
        QuickTool("Class", "Add to your week", Icons.Outlined.CalendarMonth, Color(0xFFB68E35), onAddClass),
    )

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Explore",
            onBack = onBack,
            eyebrow = "Your workspace",
        )
        BasicText(
            text = "Study, organise, and create — all in one place.",
            style = type.caption.copy(color = colors.textTertiary),
            modifier = Modifier.padding(horizontal = PagePadding, vertical = 4.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = PagePadding,
                top = 12.dp,
                end = PagePadding,
                bottom = BottomContentPadding,
            ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(tools, key = { it.title }) { tool ->
                GlassSurface(
                    modifier = Modifier.fillMaxWidth().height(132.dp),
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(14.dp),
                    elevated = false,
                    onClick = tool.onClick,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = null,
                            tint = tool.color,
                            modifier = Modifier.padding(2.dp),
                        )
                        BasicText(
                            text = tool.title,
                            style = type.cardTitle.copy(color = colors.textPrimary),
                        )
                        BasicText(
                            text = tool.description,
                            style = type.caption.copy(color = colors.textSecondary, fontSize = 10.sp),
                        )
                    }
                }
            }
        }
    }
}
