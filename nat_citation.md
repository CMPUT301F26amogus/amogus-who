# AI Citations

1. GitHub Copilot selected GPT-6 Luna to complete this task, because I'm tired:

   > take PeriodSelect in AddEditLottery, edit them such that it takes in two parameters called 
   'start' and 'end', and mutate them with startDate and endDate so that the information can be 
   used outside the function's scope

   2026-11-26
2. GitHub Copilot selected GPT-6 Luna to implement the following test cases:

   > There is a file in the root of the project with a list of User Stories and a file under the 
   > androidTest package that stores some unit tests for them. Could you generate some unit tests 
   > for US 02.04.01 TO US 02.04.07? Don't run them in this session because I do expect them to fail
   > in the app's current state.

   2026-11-27
3. GitHub Copilot selected GPT-6 Luna to fix the following feature for US 02.04.06:

   > Fix the updateLottery function in the Model class so that I can update an existing lottery. 
   > Expect the ID of the lottery to update as one of the parameters on top of the same parameters 
   > used to create a new lottery. Ask for any clarifications and outline any assumptions.

   2026-11-28
4. GitHub Copilot selected GPT-6 to ensure a smoother experience with this prompt:

   > Awesome! Now can you also modify the actions of each button on AddEditLotteryController and 
   > OwnerLotteriesController so that the ones that do navigation don't switch pages until the model
   > notifies all views?

   2026-11-28
5. GitHub Copilot selected GPT-6 to finish US 02.09.01 with the following prompt:

   > LotteryWaitlistView should list Entrants in the waitlist of a given lottery, navigated to 
   > through the OwnerLotteriesView. It should list the name of the entrant and the WaitlistEntry 
   > status, similarly to the OnwerLotteriesView. Could you build upon the existing code to provide 
   > this functionality, and then generate the Preview so that I can see your changes with an 
   > example list?

   2026-11-28
6. GitHub Copilot selected GPT-6 to generate the following unit test:

   > Now write a user story test for it (US 02.09.01) and run it

   2026-11-28
7. GitHub Copilot selected GPT-6 to implement the following fix:

   > Currently the app does not use the INACTIVE status for lotteries. On creation, whether the 
   > registration period is present or not, the lottery is marked as OPEN. I need the app to 
   > recognize when the lottery status should be INACTIVE or OPEN as soon as the lottery is created 
   > or updated. Much like how the app currently automatically sets a lottery to DRAWN when the 
   > registration end passes, I need it to also automatically update the status from INACTIVE to 
   > OPEN and vice versa, based on the passing of registration start and updating registration start 
   > to a future date. Theoretically, no views should be modified as this is a backend feature. Ask 
   > for clarification.

   2026-11-28
8. GitHub Copilot selected GPT-6 Luna to implement the following:

   > This is great when the registration dates are being edited, but it doesn't seem to work with 
   > the passing of time. Staying on the page when the clock strikes 12 doesn't update it when it is 
   > the start date. Navigating the app doesn't update it either. It only changed when I saved the 
   > "new registration date" (I didn't change anything but I clicked the save button). How can you 
   > modify the app's update function so that it always notes the local date, therefore being able 
   > to update the lottery statuses?

   2026-11-29
9. GitHub Copilot selected GPT-6 Luna to implement the following:

   > Would it be possible to call update whenever the Firebase database gets updated? (Live updates 
   > essentially.)

   2026-11-29
10. GitHub Copilot selected GPT-6 Luna to implement the following for US 02.04.08:

   > In AddEditLottery, I want to add an additional option at the bottom of the expanded campsites 
   > list. It should navigate to the SearchResultsView page. It should be labelled "Add more 
   > campsites" and have a plus icon instead of a checkbox.

   2026-11-29
11. GitHub Copilot selected GPT-6 Luna to visualize this page to make development easier 
    for me:

   > Generate a preview for SearchResultsView where the page it navigated from is AddEditLottery

   2026-11-29
12. GitHub Copilot selected GPT-6 Luna to implement the following change to give it some polish:

   > In SearchResultsView, make the lazy column render all the way down until reaching the footer, 
   > and have the Add Lotteries button render on top of it
   
   2026-11-29
13. GitHub Copilot selected GPT-6 Luna to implement the same as above:

   > now employ the same lazy column rendering but in AddEditLottery.

   2026-11-29
14. GitHub Copilot selected GPT-6 Luna to implement this function to get closer to finishing US 02.04.08:

   > Given the extraCompose I added to EntrantCampsiteCard, make it so that when the previousPage is 
   > AddEditLottery, a checkbox is placed in the card opposite the existing Details button. 
   > Furthermore, the checkbox should be associated with the campsite by ID, where once the Add 
   > lotteries button is pressed it is added to the selected campsites in AddEditLottery. This 
   > function should be called onAddToSelection in SearchResultsController.

   2026-11-29
15. GitHub Copilot Fusion, GPT-6 Luna, bug fixing:

   > It doesn't seem to be saving the campsites properly. They don't appear in the dropdown after 
   > selection in SearchResultsView, and they don't preserve the checkbox either, regardless of 
   > where you navigate to and from. Fix please?

   2026-11-29

16. GitHub Copilot Fusion, GPT-6 Luna, bug fixing:
   
   > I notice that these campsites, that don't belong to the user, are now showing up as available 
   > to select in other lotteries. That shouldn't be allowed, because we should only select other 
   > campsites for one specific lottery. It doesn't mean that they are allowed to be selected when 
   > creating new lotteries. Furthermore, when foreign (not owned by the user) campsites are 
   > deselected from a lottery, they shouldn't be selectable again until added from 
   > SearchResultsView. Start by telling me why these campsites show up where they're not supposed 
   > to, then lay out a plan before you go ahead and implement a new fix.

   2026-11-29

17. GitHub Copilot Fusion, GPT-6 Luna, Hail Mary feature implementation:

   > Nice. Instead of adding foreign campsites directly upon creation or updating, it should notify 
   > the owners of the foreign campsites, one notification per campsite, so that they can accept or 
   > decline the invite. Upon accepting, the lottery should automatically update the campsite list 
   > to show the newly accepted campsite, AND it should add the new owner to the lottery if it's not 
   > already present. Upon declining, it should remove the campsite from the lottery altogether. But 
   > when neither has yet to happen, it should be in a state of pending, so it should be labelled as 
   > such when the user adds it to their list. In a state of pending, it also should not appear on 
   > the list officially, so that entrants don't see it listed on their lottery screens until it is 
   > accepted. There are functions in AddEditLotteryController (should they be there?) called 
   > onAcceptInvite and onRejectInvite, which you should build off of. This is a bigger response 
   > than normal, and this criteria has a bunch of implications. Think about it, ask some questions, 
   > then come up with a plan. I'll let you know once I approve of you to implement.

   2026-11-29

18. Copilot Fusion, GPT-6 Luna, quick colour fix:

   > Fix the header, footer, and background colours for AddEditCampsite, MessagesView, and 
   > ProfileSettingsView to be consistent with other pages and change based on the role of the user.
   
   2026-11-30

19. Copilot Fusion, GPT-6 Luna, quick fixes to AddEditLottery:

   > Two constraints for AddEditLotteries: delete button should have a confirmation pop-up before 
   > deleting; name, campsites, registration period, winners and waitlist caps should not be 
   > editable when lottery is drawn, only have booking period and ability to delete. Ask questions, 
   > formulate plan before continuing.
   
   2026-11-30
   
20. Copilot Fusion, GPT-6 Luna, quick user story clutch:

   > for owner's campsite list view, add a button for a calendar using just a calendar logo. when pressed, the calendar compose used to reserve a site should show up to display the available dates to the owner, but of course remove the ability to select dates for this view only.

  2026-11-30
