package com.example.code.views

import Model
import View
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.twotone.Star
import androidx.compose.material3.Divider
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.code.controllers.RatingController
import com.example.code.controllers.ReviewsController
import com.example.code.model.Campsite
import com.example.code.model.Rating
import com.example.code.ui.theme.CodeTheme
import com.google.apps.card.v1.Columns

open class ReviewsView (model: Model) : View(){

    val controller = RatingController(model)

    var headerBackgroundColor = entrantHeaderBackgroundColor
    var headerTextColor = entrantHeaderTextColor
    var bodyBackgroundColor = secondaryGreenColor
    var footerTextColor = entrantFooterTextColor
    var footerBackgroundColor = entrantFooterBackgroundColor
    var footerButtonColor = entrantFooterButtonColor
    var headerText = "Reviews"

    var campName = "Camp Sigma"
    var location = "Jasper"
    var aveRating = "X.x"
    var reviewList : List<Rating> = emptyList()
    var myCampsite : Campsite? = null
    var myCampsiteId : String = ""
    var myUserId = ""

    override fun update(model: Model) {
        model.getUserObj { myUserId = it?.deviceId?: "" }
        myCampsite = model.gettTempCampsite()
        if (myCampsite != null){
            reviewList = myCampsite!!.ratings
            aveRating = myCampsite!!.ratingText
            campName = myCampsite!!.name
            myCampsiteId = myCampsite!!.id
            location = myCampsite!!.location
        }
        else {
            reviewList = emptyList()
            aveRating = "0.0"
        }
    }

    @Composable
    fun ShowScreen(navController: NavController){
        var showReviews by remember { mutableStateOf(true) }
        var reviewRating by remember { mutableIntStateOf(0) }
        var resultMessage by remember { mutableStateOf("") }
        Column() {
            Row() {
                Header(
                    headerText = "Search Results",
                    backgroundColor = headerBackgroundColor,
                    textColor = headerTextColor,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        color = bodyBackgroundColor
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CampTitle(
                    campName = campName,
                    campLocation = location,
                    rating = aveRating,
                    textColor = primaryGreenTextColor
                )
                if (showReviews){
                    ReviewBody { showReviews = !showReviews }
                }
                else {
                    CreateBody(
                        rating = reviewRating,
                        onRatingChanged = { new ->
                            reviewRating = new
                        },
                        onCancel = {showReviews = !showReviews},
                        onCreate = { title, text ->
                            controller.submit(
                                campId = myCampsiteId,
                                score = reviewRating,
                                title = title,
                                review = text,
                                onResult = { pass, result ->
                                    resultMessage = result
                                    if (pass){ showReviews = !showReviews }
                                }
                            )
                            showReviews = !showReviews
                        }
                    )
                }
                Text (
                    text = resultMessage,
                    fontSize = 13.sp,
                    color = textColor,
                    modifier = Modifier.testTag("reviewMessage"),
                )
            }
            Row() {
                Footer(
                    navController = navController,
                    textColor = footerTextColor,
                    backgroundColor = footerBackgroundColor,
                    buttonColor = footerButtonColor,
                )
            }
        }
    }

    @Composable
    fun CampTitle(
        campName: String,
        campLocation: String,
        rating: String,
        textColor : Color
    ) {
        Row (
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = cardAccent,
                    shape = RoundedCornerShape(8.dp)
                )
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = campName,
                    color = textColor,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = campLocation,
                    color = textColor,
                    fontSize = 15.sp,
                )
            }
            Column(
                modifier = Modifier.height(48.dp),
                verticalArrangement = Arrangement.Top,
            ) {
                IconButton(
                    onPress = {},
                    fillColour = primaryPurple,
                    textColor = secondaryPurple,
                    label = rating,
                    icon ={
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Star",
                            tint = secondaryPurple
                        )
                    },
                    tag = "RatingsDisplay"
                ).Draw()
            }
        }
    }

    @Composable
    fun ReviewBody(onWrite: () -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LazyColumn (
                modifier = Modifier
                    .padding(vertical = 8.dp)
                    .fillMaxWidth()
                    .height(425.dp)
                    .background(
                        color = cardAccent,
                        shape = RoundedCornerShape(8.dp)
                    ),
                verticalArrangement = Arrangement.spacedBy(25.dp)
            ){
                items(reviewList){ review ->
                    ReviewItem(
                        entrantName = review.userId,
                        ratingValue = review.score,
                        title = review.title,
                        text = review.review
                    )
                }
            }
            IconButton(
                onPress = onWrite,
                fillColour = light,
                textColor = secondaryPurple,
                label = "Write Review",
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.Create,
                        contentDescription = "Pencil",
                        tint = secondaryPurple
                    )
                },
                tag = "WriteReviewButton"
            ).Draw()
        }
    }

    @Composable
    fun ReviewItem(
        entrantName: String,
        ratingValue: Int,
        title: String = "",
        text: String = "",
        showSelect : Boolean = false,
    ) {
        Column(  // The whole thing
            modifier = Modifier.padding(top = 8.dp)
        ) {
            Row(  //  The upper half
                modifier = Modifier
                    .padding(bottom = 12.dp, start = 16.dp, end = 24.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy( space = 4.dp, alignment = Alignment.Start),
                verticalAlignment = Alignment.Top
            ) {
                Column(  //  title, names and stuff
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = primaryTextColor
                        )
                    }

                    Row () {
                        for (i in 1..5){
                            if (i <= ratingValue) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = "Star",
                                )
                            }
                            else {
                                Icon(
                                    imageVector = Icons.TwoTone.Star,
                                    contentDescription = "Star",
                                )
                            }
                        }
                    }

                    Text(
                        text = entrantName,
                        fontSize = 14.sp,
                        color = primaryTextColor
                    )
                }
            }
            if (text.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = text,
                        fontSize = 14.sp,
                        color = primaryTextColor
                    )
                }
            }
            Box(
                modifier = Modifier
                    .height(2.dp)
                    .fillMaxWidth()
                    .background(color = primaryTextColor)
                    .padding(horizontal = 14.dp)
            )
        }
    }

    @Composable
    fun CreateBody(rating: Int, onRatingChanged: (Int) -> Unit, onCancel: () -> Unit, onCreate: (String, String) -> Unit) {
        var title by remember { mutableStateOf("") }
        var text by remember { mutableStateOf("") }
        Column(
            verticalArrangement = Arrangement.spacedBy(space = 15.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .background(
                        color = cardAccent,
                        shape = RoundedCornerShape(8.dp)
                    )
            ){
                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(space = 8.dp, alignment = Alignment.Top)
                ) {
                    Text(
                        text = "Leave a Rating*",
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryGreenTextColor
                    )
                    Row(){
                        for (i in 1..5){
                            Icon(
                                modifier = Modifier
                                    .clickable(
                                        enabled = true,
                                        onClick = {
                                            onRatingChanged(i)
                                        }
                                    )
                                    .size(48.dp),
                                imageVector = if (rating < i) {Icons.TwoTone.Star} else {Icons.Filled.Star},
                                contentDescription = "SelectableStars"
                            )
                        }
                    }
                }

            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = cardAccent,
                        shape = RoundedCornerShape(8.dp)
                    ),
                horizontalArrangement = Arrangement.Start
            ){
                Column(
                    modifier = Modifier
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Leave a Review",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryGreenTextColor
                    )
                    Text(
                        text = "(optional)",
                        fontSize = 18.sp,
                        color = textColor
                    )
                    Column (
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TextField(
                            modifier = Modifier
                                .fillMaxWidth(),
                            value = title,
                            onValueChange = {
                                title = it
                            },
                            label = {Text("Title")},
                        )
                        TextField(
                            modifier = Modifier
                                .fillMaxWidth(),
                            value = text,
                            onValueChange = {
                                text = it
                            },
                            label = {Text("Review")},
                        )
                    }

                }
            }
            Row(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ){
                IconButton(
                    onPress = onCancel,
                    fillColour = cardAccent,
                    textColor = secondaryPurple,
                    label = "Cancel",
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Clear,
                            contentDescription = "close",
                            tint = secondaryPurple
                        )
                    },
                    tag = "CancelButton"
                ).Draw()
                IconButton(
                    onPress = {onCreate(title, text)},
                    fillColour = cardAccent,
                    textColor = secondaryPurple,
                    label = "Write Review",
                    icon = {
                        Icon(
                            imageVector = Icons.Outlined.Create,
                            contentDescription = "Edit",
                            tint = secondaryPurple
                        )
                    },
                    tag = "CreateReviewButton"
                ).Draw()
            }
        }
    }

}

@Preview(showBackground = true)
@Composable
fun ReviewsPreview() {
    val mp = ReviewsView(Model())
    mp.aveRating = "4.6"
    mp.reviewList = List<Rating>(
        size = 3,
        init = {
            if (it == 0){
                Rating(
                    "01",
                    campsiteId = "01",
                    score = 5
                )
            }
            else if (it ==1){
                Rating(
                    "02",
                    campsiteId = "01",
                    score = 3,
                    title = "Strong Title or Something",
                    review = "According to all known laws of aviation, there is no way a bee should be able to fly." +
                            "Its wings are too small to get its fat little body off the ground." +
                            "The bee, of course, flies anyway because bees don't care what humans think is impossible." +
                            "Yellow, black. Yellow, black. Yellow, black. Yellow, black." +
                            "Ooh, black and yellow!" +
                            "Let's shake it up a little." +
                            "Barry! Breakfast is ready!" +
                            "Coming!" +
                            "Hang on a second." +
                            "Hello?" +
                            "Barry?" +
                            "Adam?" +
                            "Can you believe this is happening?" +
                            "I can't." +
                            "I'll pick you up." +
                            "Looking sharp." +
                            "Use the stairs, Your father paid good money for those."
                )
            } else {
                Rating(
                    "03",
                    campsiteId = "01",
                    score = 1,
                )
            }
        }
    )
    CodeTheme {
        (
                mp.ShowScreen(rememberNavController())
        )
    }
}