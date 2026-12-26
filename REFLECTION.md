# Reflection
### First Prompt:
- "Now I want you to create a level 2 and a level 3 that fits with the same theme as level 1. Make sure that there is always more than one way to escape. Like if the player is in a box of walls then there must be at least two ways to exit the box. The player and the exit to win the level should be in the same area. Make the map bigger and make sure that level 3 is bigger than level 2. Increase the difficulty as the level goes up, but it must be possible to beat. Leave a circle of box in the middle that has a hole in the middle. thats where the crow sprite will be. Don't do anything to the crow sprite just know that it will be there. Include a skip button on the right top of all three levels that allow you to skip to the next level with their current amount of lifes. The white bird should not be in the same location as the previous levels and should not be anywhere infront of the player at the start to avoid possible instant kill. Read AGENTS.md and SPECS.md and DECISIONS.md before doing this. Do not move ahead of step 7 as said in DECISIONS.md"
- I placed my words with everything that I needed in the levels into this prompt, but it was too large for the AI to process, and so the response that I recieved was "API Request Failed". It brought to my mind that I should split this into multiple different prompts, and not to be handled at once. 
### Second Prompt:
- "I want you to create level 2, which is a larger grid then level 1. It must use the same theme of the walls and dirt as level 1. Place a box in the middle so I can place the crow sprite later on. Do not build anything other then what I have said.
- ```java
    String[] levelTwoLayout = {
            "###############",
            "#...#.......#.#",
            "###.#.#####.#.#",
            "#...#.....#.#.#",
            "#.#######.#.#.#",
            "....#.....#.#DE",
            "###.#.#####.#.#",
            "#...#.#.....#.#",
            "#.###.#.#####.#",
            "#.....#.......#",
            "###############"
        };
        int[][] levelTwoApples = {
            {13, 9}, {1, 1}, {3, 9}, {9, 3}, {5, 5}, {6, 1},
            {7, 8}, {11, 6}, {1, 5}, {3, 3}, {11, 1}, {1, 8}
        };
    ```
- The AI did exactly what I asked for: the larger grid, the same walls and dirt, and a box in the middle. However, it really is just a box in the middle, which makes it actually easier to beat than the first level. 
### Third Prompt:
- "I noticed that the level 2 only has a box in the middle, which does not make the level harder. Make it so that its like a maze, and that it must be able to reach the exit."
- ```java
    String[] levelTwoLayout = {
            "###############",
            "#.............#",
            "#..##.######..#",
            "#.....#####...#",
            "#.....#####.#.#",
            "...#..#####.#DE",
            "#......####.#.#",
            "#...##...####.#",
            "#...##...####.#",
            "#.............#",
            "###############"
        };
        int[][] levelTwoApples = {
            {11, 6}, {1, 1}, {1, 9}, {3, 1}, {4, 9}, {5, 2},
            {6, 1}, {6, 6}, {8, 1}, {8, 7}, {9, 9}, {10, 1}
        };
    ```
- The AI removed the box that I had previously and just clumped a lot of boxes together in the middle of the grid. I had to ask another prompt to fix the issue.
### Fourth Prompt:
- "I noticed that there is a lot of random clumps of walls in the middle. I want it to be like an actual maze that the player can go through."
- ```java
    String[] levelTwoLayout = {
            "###############",
            "#.....#.......#",
            "#.###.#.###.#.#",
            "#...#.#.#...#.#",
            "#.###.###.###.#",
            "....#.....#..DE",
            "###.##.#.##.###",
            "#...#.....#.#.#",
            "#.###.#.#.#.#.#",
            "#.....#.......#",
            "###############"
        };
        int[][] levelTwoApples = {
            {13, 1}, {1, 9}, {3, 1}, {8, 6}, {13, 9}, {8, 1},
            {1, 4}, {5, 8}, {5, 3}, {10, 3}, {3, 6}, {11, 7}
        };
    ```
- The AI fixed the issue and presented me with a possible maze that the user could actually use. Then, I move onto the next level that I had to create and placed another prompt to do that. 
### Fifth Prompt: 
- "Now create the third level that is harder than the previous and make sure that just like the previous level that it is possible to reach the exit by the player and put the white bird in different location"
- ```java
    String[] levelThreeLayout = {
            "#################",
            "#.........#.....#",
            "#.#####.#.#.#.###",
            "#.#...#.....#...#",
            "###.#.#.#.#####.#",
            "#...#...#.....#.#",
            "..#####.#.#####DE",
            "#...#...#.#.....#",
            "#.#.#.#.#.#.#.#.#",
            "#.#.#.#.....#...#",
            "#.###.###.#####.#",
            "#.........#.....#",
            "#################"
        };
        int[][] levelThreeApples = {
            {1, 1}, {7, 1}, {13, 1}, {3, 3}, {15, 3}, {1, 5}, {9, 5},
            {13, 5}, {5, 7}, {11, 7}, {15, 7}, {3, 9}, {7, 9}, {11, 9},
            {1, 11}, {9, 11}
        };
    ```
- The AI completed the maze and I tested it by running the game. I was able to beat the game within three minutes of playing. Though the chasing sprite wasn't created yet, it was still a viable product. 