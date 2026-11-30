package com.example.code.views

import Model
import Tab
import View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import coil3.compose.AsyncImage
import com.example.code.controllers.ImagesController
import com.example.code.model.UploadedImage
import com.example.code.ui.theme.CodeTheme
import java.time.LocalDate
import java.time.ZoneId

// see [26.a] in Citation.md
/**
 * the admins screen for browsing every uploaded picture (US 03.06.01) and removing them (US 03.03.01)
 *
 * campsite photos and profile pictures each get a tab, the search bar looks for who uploaded it
 * or what its a picture of and the x on a picture asks before removing it
 *
 * @param model the model to load and remove pictures with
 */
class ImagesView(model: Model) : View() {
    val controller = ImagesController(model)

    // every picture, the tabs and search filter on the screen so they dont reload anything
    val images = mutableStateListOf<UploadedImage>()

    // false until the first load answers so the screen can say its loading instead of empty
    var loaded by mutableStateOf(false)

    private val tilePlaceholder = Color(0xffd9d9d9)
    private val removeText = Color(0xff8c1d18)

    // loads the pictures fresh every time the screen opens and after one is removed
    private fun loadImages() {
        controller.onImages {
            images.clear()
            images.addAll(it)
            loaded = true
        }
    }

    @Composable
    fun ShowScreen(navController: NavController) {
        var kind by remember { mutableStateOf(UploadedImage.Kind.CAMPSITE) }
        var query by remember { mutableStateOf("") }
        // the picture the admin tapped x on, the popup shows while its set
        var toRemove by remember { mutableStateOf<UploadedImage?>(null) }
        var error by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(Unit) { loadImages() }

        val showing = controller.filter(images, kind, query)
        // the open tab is the same green as the grid and the other one is lighter like the mockup
        // campsite photos goes first like the mockup
        val tabs = listOf(UploadedImage.Kind.CAMPSITE, UploadedImage.Kind.PROFILE).map { tabKind ->
            Tab(
                name = tabName(tabKind),
                color = if (tabKind == kind) primaryGreenColor else secondaryGreenColor,
                option = { kind = tabKind },
            )
        }

        Column {
            Row {
                Header(
                    headerText = "Images",
                    backgroundColor = adminHeaderBackgroundColor,
                    textColor = adminHeaderTextColor,
                )
            }
            Row(modifier = Modifier.height(50.dp).fillMaxWidth()) {
                TabManager(tabs, tabName(kind), backgroundColor = adminHeaderBackgroundColor)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(primaryGreenColor),
            ) {
                SearchBox(query, kind) { query = it }
                error?.let {
                    Text(
                        text = it,
                        color = removeText,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp).testTag("imageError"),
                    )
                }
                if (showing.isNotEmpty()) {
                    Text(
                        text = controller.countLabel(showing.size, kind),
                        color = primaryGreenTextColor,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 6.dp).testTag("imageCount"),
                    )
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    if (showing.isEmpty()) {
                        Text(
                            text = when {
                                !loaded -> "Loading pictures..."
                                images.none { it.kind == kind } -> "No ${tabName(kind).lowercase()} have been uploaded"
                                else -> "No pictures match"
                            },
                            color = primaryGreenTextColor,
                            fontSize = 16.sp,
                            modifier = Modifier.align(Alignment.Center).testTag("noImages"),
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize().testTag("imageGrid"),
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(showing, key = { "${it.kind}-${it.ownerId}" }) { image ->
                                ImageTile(image) { toRemove = image }
                            }
                        }
                    }
                }
            }
            Row {
                Footer(
                    navController = navController,
                    textColor = adminFooterTextColor,
                    backgroundColor = adminFooterBackgroundColor,
                    buttonColor = adminFooterButtonColor,
                )
            }
        }

        toRemove?.let { image ->
            AlertDialog(
                onDismissRequest = { toRemove = null },
                title = { Text("Remove picture?") },
                text = {
                    Text(
                        when (image.kind) {
                            UploadedImage.Kind.CAMPSITE ->
                                "The photo of ${image.name} will be deleted. The campsite stays."
                            UploadedImage.Kind.PROFILE ->
                                "${image.name.ifBlank { "This user" }}'s profile picture will be deleted. Their profile stays."
                        }
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            toRemove = null
                            controller.onRemove(image) { result ->
                                error = result.exceptionOrNull()?.let { it.message ?: "Couldn't remove the picture" }
                                if (result.isSuccess) loadImages()
                            }
                        },
                        modifier = Modifier.testTag("confirmRemoveImage"),
                    ) { Text("Remove", color = removeText) }
                },
                dismissButton = {
                    TextButton(onClick = { toRemove = null }) { Text("Cancel") }
                },
            )
        }
    }

    private fun tabName(kind: UploadedImage.Kind) = when (kind) {
        UploadedImage.Kind.CAMPSITE -> "Campsite photos"
        UploadedImage.Kind.PROFILE -> "Profile pictures"
    }

    // the rounded search bar, the x clears it once something is typed
    @Composable
    private fun SearchBox(query: String, kind: UploadedImage.Kind, onChange: (String) -> Unit) {
        TextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            placeholder = {
                Text(if (kind == UploadedImage.Kind.CAMPSITE) "Search by uploader or campsite" else "Search by name")
            },
            leadingIcon = { Icon(Icons.Outlined.Menu, contentDescription = null) },
            trailingIcon = {
                if (query.isEmpty()) {
                    Icon(Icons.Outlined.Search, contentDescription = null)
                } else {
                    IconButton(onClick = { onChange("") }, modifier = Modifier.testTag("clearImageSearch")) {
                        Icon(Icons.Outlined.Clear, contentDescription = "Clear search")
                    }
                }
            },
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color(0xffece6f0),
                unfocusedContainerColor = Color(0xffece6f0),
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp)
                .testTag("imageSearch"),
        )
    }

    // one picture with the x in its corner and what its of and when it went up under it
    @Composable
    private fun ImageTile(image: UploadedImage, onRemove: () -> Unit) {
        val tag = "${image.kind}-${image.ownerId}"
        Column(modifier = Modifier.testTag("imageTile-$tag")) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tilePlaceholder),
            ) {
                // stays grey if the link cant be loaded
                AsyncImage(
                    model = image.url,
                    contentDescription = "Picture of ${image.name}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(28.dp)
                        .testTag("removeImage-$tag"),
                ) {
                    Box(
                        modifier = Modifier.size(24.dp).clip(CircleShape).background(dangerousActionColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = "Remove picture of ${image.name}",
                            tint = dark,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Text(
                text = image.name,
                color = primaryGreenTextColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            Text(controller.dateLabel(image), color = primaryGreenTextColor, fontSize = 10.sp)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ImagesViewPreview() {
    val view = ImagesView(Model())
    fun on(day: LocalDate) = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val today = LocalDate.now()
    view.images.addAll(
        listOf(
            UploadedImage("", UploadedImage.Kind.CAMPSITE, "pine", "Pine Ridge Site 12", "Alex John", on(today.minusDays(1))),
            UploadedImage("", UploadedImage.Kind.CAMPSITE, "lake", "Lakeside Site 4", "Bob Bob", on(today.minusDays(3))),
            UploadedImage("", UploadedImage.Kind.CAMPSITE, "aspen", "Aspen Grove Site 7", "Barney Cole", on(today.minusDays(6))),
            UploadedImage("", UploadedImage.Kind.CAMPSITE, "birch", "Birch Hollow Site 2", "John Guy", on(today.minusDays(11))),
            UploadedImage("", UploadedImage.Kind.PROFILE, "alex", "Alex John", "Alex John", on(today)),
        )
    )
    view.loaded = true
    CodeTheme {
        view.ShowScreen(rememberNavController())
    }
}
