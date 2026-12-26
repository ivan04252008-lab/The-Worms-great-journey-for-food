## The Worm's great journey for food
- Name: Ivan Yang
- Twist: Special apples that when used give either buff to player or debuff to enemy. The apples change the game play for the player, making it easier to go through levels. The test should check if the effects are temporary.

## Steps in creating the game
| # | Step | Oracle |
|---|------|--------|
| 1 | Create the grid for the dirt land and make the worm appear | eyes |
| 2 | Make the player move be able to move around | eyes (focus trap lives here) |
| 3 | Make the grass walls to stop collision and door that opens when requirements are met | test / run |
| 4 | Create the White bird's movements and lose screen when out of lifes | eyes + run |
| 5 | Create the title screen and the status line of their current object | eyes |
| 6 | Create the win screen with the number of stars based on apples collected and restart at the start if button pressed | run |
| 7 | Create a level 2 and 3 that are each harder than the last with a skip level button | test / run |
| 8 | Create the crow's movement chasing the player around| test + eyes |
| 9 | Create an animation to represent getting hit or picking item that is obvious to the player | eyes |
| 10 | Create the red, green, and yellow apple that has the ability to slow enemy, make player faster, or gain health | run |
| 11 | Create a Item bar that allows player to use them whenever after picked up | run |

## Tour
| Requirement | Where to see it |
|-------------|-----------------|
| Two kind of opponets | The white bird randomly roams around the land while the crow chases the player once seen |
| Four kind of object in this world | Walls of grass, apples for both stars and exit unlock, special apples to eat, and Exit that opens when requirement are met |
| Three stages | There is a skip button on the top right to click on |
| Animations | The worm (the player), the white bird, and crow each has four frames with seperations based on going left or right. The birds walking while the worm crawls |
| Twist | The special apples that grant powers are the red that gives Health, the green that gives speed, and the yellow that slows both white bird and crow |

### Entry 1 - Create the grid for the dirt land and make the worm appear
- Prompts: "Create the grid of this game with the color similar to dirt that fits the images of the 32 by 32 sprite clearly for the user to see. Once finished, place the player, which is the worm sprite in the left middle of the grid with it facing the right at the start. Make sure to edit the files approprately and read the rules stated by both the SPECS.md and AGENTS.md without editing them"
- Result: ACCEPTED. Zoo AI edited the file Grid.java with the requested color and adjusted the shape of each cell to fit the sprite. Edited the PixelSprite.java and GamePanel.java to allow the sprite to be visible on the cells at all time.
- Verified by: I ran the commands java Main.java in my vs code terminal and saw that the cells were colored brown with slight variations between each seperate tile, presenting a checker style with the worm (player) being in the left middle. 159 lines incremented and 67 lines removed.
- Went wrong: The location the worm faces was opposite to the requested. Ran a request and it fixed.

### Entry 2 - Make the player move be able to move around
- Prompts: "Read the second step inside the file DECISIONS.md. Make sure the player is able to move around with their keyboards, allowing both wasd and the arrow keys. The frames of the player must use their respective frames for directions of left and right with them acting as 4 frames every time they move from one tile to the other. Make sure to follow the rules stated by SPECS.md and AGENTS.md without editing any of them"
- Result: ACCEPTED. Zoo AI edited mostly the the files Player.java, PlayerTest.java, and PixelSprite.java to allow the frames to appear to make the worm (player) actually look like its moving instead of teleportation.
- Verified by: I ran the command java Main.java in my vs code terminal and tested the movement through both arrow keys and wasd. The worm functioned exactly as expected with the frames changing to allow the user to see the direction the worm is going in. 747 lines incremented and 45 lines removed.
- Went wrong: The movement that goes up and down is a bit limited due to my lack of png for those movements. The speed is also too quick for the user to focus on the worm.

### Entry 3 - Create the White bird's movements and lose screen when out of lifes
- Prompts: "Implement the 4 frames on the birds movement where there is seperate png for the left and the right. Ensure that the birds movement is completely random and that the bird is slightly slower than the player to allow player to escape. Make sure that there is a losing screen that shows some motivational words. There must be a restart button below those motivational words that reset the lives and the location of all sprites"
- Result: ACCEPTED. The Zoo AI's main changes was that it created new java files for the movement of the white bird and the ability to make the player lose a health. The other part was the the bird to teleport back to the original area after the player loses health.
- Verified by: I ran the command java Main.java and the bird was moving slower than the player and it was moving randomly. I then controlled the player to ensure it was working correctly and tested the lose screen when I hit into the bird three times with both the bird and the worm teleporting back to their spawn after each player life was gone. 1036 lines incremented and 42 lines removed.
- Went wrong: The bird's movement was sometimes moving back and forth being stuck in a singular place.

### Entry 4 - Create a level 2 and 3 that are each harder than the last with a skip level button
- Prompts: "Create the second and third level of the game with the same theme as the first level, but make each level harder than the last one. Ensure that the levels always have more than one way of reaching to the end and place the white bird in different starting location in each level. Make a skip button that allows for the player to skip the level with the amount of life they had when they clicked the button"
- Result: REJECTED the first diff. The zoo code AI had created seperate file for each level of the game, which I did not ask for. It could have used the same file that was created for the original level one. Re-Prompted: "make the level without creating seperate files for the levels and use the same simple method in level one". ACCEPTED: the AI removed the seperate files and added the lines to the originally created file. 730 lines incremented and 88 lines removed.
- Verified by: I ran the command java Main.java and played the game. I checked that the skip button allows you to maintain your health and move on to the next level with the victory screen based on the amount of apples that you have before entering the exit. I then tried to purposely lose health and check if the health is maintained upon entering the next level. 
- Went wrong: The level 2 had occurances where you could not pass through without losing a health or that there was no real increase in difficulty across the levels.

### Entry 5 - Create the crow's movement chasing the player around
- Prompts: "Create the movement of the crow sprite that will chase the player on level 2 and level 3. The chase must only start when the crow sees the user through areas not blocked by the walls with bigger range of sight the higher the level is. The crow must be slower than the white bird and will stop chasing after 5 second of losing sight. After they lose sight of the player, if 10 seconds has passed, the crow must walk back to its start position"
- Result: "REJECTED the first diff. The zoo AI made a new file for the crow entity to just walk straight to the starting location, ignoring if there is any walls blocking it. Re-Prompted: "Ensure the crow sprite follows the rules of the walls and must walk to the start location through the path in the maze". ACCEPTED: the AI changed the greedy algorithm to incorporate a simple breadth-frst flood to make the crow walk through the actual gaps in the walls. 1046 lines incremented and 93 lines removed.
- Verified by: I ran the java Main.java command and first ensured that all previous methods worked normally. Then, I purposely got the crow's aggro to test if it arrives to the starting location or if it actually only sees you when your close. Next, I tried to see if it could see you through walls and if it would stop chasing you after it loses sight of the player. 
- Went wrong: The crow had issues with its placement, being placed so next to the other sprite it removes the actual difficulty of the level.

### Entry 6 - Create the red, green, and yellow apple that has the ability to slow enemy, make player faster, or gain health
- Prompts: "Using the same three apples in the starting screen, make it so that the red apple grants you health, the yellow apple slows the enemy, and the green apple speeds up the player. Ensure that nothing last longer than 5 seconds if it is a status effect. Create an item bar that stores the power up apples that the player has collected. Clicking on the apple or pressing enter will trigger the power up. There can only be one apple in the item slot at a time. The item slot must be placed in the bottom left corner. The power up must not maintain upon entering the next level"
- Result: ACCEPTED. Zoo code AI created a new file to control the effects of the power up for slowing the enemy and making the player faster. The addition health was made through giving the player back a health. 
- Verified by: I ran the command java Main.java and checked whether to effects worked. The effects worked just as expected and I tested it against using item right after another and if the item's effect maintains over the next level. 748 lines incremented and 52 lines removed.
- Went wrong: Nothing went wrong. It was successful.

## External resources
- Click here for the link to the sprite of the birds: [Garden Bird Sprite from itch.io](https://pop-shop-packs.itch.io/garden-birds-pixel-character-asset-pack)