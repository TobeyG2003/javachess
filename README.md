<h1>Java Chess Game</h1>

<h2>Description</h2>
This project implements the game of Chess built entirely with Java, using Java Swing as a GUI for user interaction, allowing users to engage in and enjoy a fully-realized game of chess.

<h2>Screenshots</h2>
<h3>Menu</h3>
<img width="486" height="400" alt="image" src="https://github.com/user-attachments/assets/f723fbc3-b5ac-44f7-a350-eccf53d621c9" />
<h3>AI Opponent</h3>
<img width="486" height="400" alt="image" src="https://github.com/user-attachments/assets/9861f7f8-a683-4795-8bf0-67a682af9182" />
<h3>En Passant</h3>
<img width="486" height="400" alt="image" src="https://github.com/user-attachments/assets/7cc65d28-cfc1-4b53-9f64-c5ebcf75b3bd" />
<h3>Promotion</h3>
<img width="486" height="400" alt="image" src="https://github.com/user-attachments/assets/c85dcf6a-464d-4c4f-94c6-15e08a6be13d" />
<h3>Castling</h3>
<img width="486" height="400" alt="image" src="https://github.com/user-attachments/assets/2936b6f5-fbbe-4062-a34c-a2f7c02d8cd1" />
<h2>Key Features</h2>
<h3>Piece Movement & Highlights</h3>
Each piece is capable of moving in adherence to the normal rules of chess, and their legal moves are displayed with highlighted squares to the user. The application automatically determines all the legal moves a pieces has, including disqualifying
normal moves if they would result in placing their own king in check.


- Pawns move one square at a time, capable of moving two only on its starting turn and capture opposing pieces only on its diagonals
- Knights move in an L-shape, moving 2 squares across a file  and 1 square across a rank or vice versa, ignoring opposing pieces in its path.
- Bishops move across the board on the diagonals.
- Rooks move across the board in straight lines.
- Queens are capable of both diagonal and straight-line movements across the board.
- Kings are capable of 1 square diagonal or straight movment.
<h3>Chess Mechanics</h3>
All the mechanics of Chess are properly implemented, between special piece interactions or game state management.


- Pawns are capable of En-Passant, allowing diagonal capture of opposing side-adjacent pawns only if they just moved two squares and only on that following turn.
- Pawns are capable of promotion, allowing them to turn into other pieces if they reached the opposing rank of the board.
- Kings and Rooks are capable of castling, allowing it to move two squares on its sides if the spaces between it and the respective rook are empty and unthreatened by other pieces, and they are only allowed if both pieces have yet to move.
- The application keeps track of moves that result in check, and forces the king or supporting pieces to respond appropriately, in addition to game-ending conditions such as stalemate (by repetition, lack of material, lack of captures/moves) or checkmate
<h3>AI Opponent</h3>
The user can play locally with another user or play against an AI opponent which will attempt to make the best moves available based on its difficulty level.


- The User can choose to play as White or Black, and the AI will control the other
- The AI uses depth levels based on selected difficulty which determines how far in terms of turns it will scan to determine the best move
- The AI selects the best move by simulating each possible move it has for all pieces and ranks the best move in terms of material, positioning, and captures. The depth determines how many further moves from each move it will search, including anticipating the
user's best possible response.
- The AI supports a depth up to 7, utilizing `alpha-beta pruning` to speed up searches.

<h3>Java Swing UI & UX</h3>

The application is built to provide readability and easy functionality, utilizing `Java Swing`


- Supports both clicking and drag/dropping pieces to select moves
- Highlights important squares such as the previous move's start and end, checked kings, and valid legal moves on selected pieces.</h4>
- Clear and concise UI, providing easy visuals and important information such as material advantage and turn history.
- Sound effects for making moves/captures.

<h2>Prereq</h2>

- Install a JDK (Java Development Kit), version 17 or newer.
- Use the same JDK installation for both `javac` and `java`.

Verify that Java is configured correctly:

```text
java -version
javac -version
```

Both commands must work and report compatible Java versions.

<h2>Usage</h2>

From the project root (the folder containing `src`, `bin`, and `README.md`),
you can run the application with VS Code or the command line.

<h3>VSCode</h3>

1. Install the **Extension Pack for Java** from the VS Code Extensions view.
2. Open the project folder in VS Code.
3. Open `src/chessgamegui.java`.
4. Use **Run > Run Without Debugging** or select **Run Java** above
   `public static void main(String[] args)`.

<h3>Terminal</h3>

Compile all source files, then launch the application:

```bash
javac -d bin src/*.java src/pieces/*.java
java -cp bin chessgamegui
```

<h3>Folder Structure</h3>

- `src/`: Java source files
- `src/pieces/`: chess piece classes
- `bin/`: compiled `.class` files

<h2>Future improvements</h2>

- Improvements to the UI design to be more visually appealing.
- Server functionality to allow online-play, including lobbies/match browser, or quick-matchmaking (Potential ELO system).
- Improved AI decision making and turn speed (Higher accuracy bots like stockfish use depths 10-16+, currently impossible with current AI thinking speeds)




