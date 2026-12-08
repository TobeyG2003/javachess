import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import pieces.*;

public class chessgamegui extends JFrame {
    private final ChessSquareComponent[][] squares = new ChessSquareComponent[8][8];
    private final chessgame game = new chessgame();
    private JTextArea moveHistoryArea;
    private JLabel turnLabel;
    private JLabel whiteCapturesLabel;
    private JLabel blackCapturesLabel;
    private final JLabel[] rankLabels = new JLabel[8];
    private final JLabel[] fileLabels = new JLabel[8];
    private CardLayout cardLayout;
    private JPanel mainContainer;
    private JComboBox<String> colorBox;
    private JComboBox<String> opponentBox;
    private JComboBox<String> difficultyBox;
    private JButton undoButton;
    private boolean playAsBlack = false;
    private boolean vsAi = false;
    private boolean isAiThinking = false;
    private JPanel boardPanel;
    private JLabel dragPieceLabel;
    private position dragStartPos = null;
    private boolean isDragging = false;

    private final Map<Class<? extends Piece>, String> pieceUnicodeMap = new HashMap<>() { //map to assign classes an icon
        {
            put(pawn.class, "\u265F"); //unicode for icons
            put(rook.class, "\u265C");
            put(knight.class, "\u265E");
            put(bishop.class, "\u265D");
            put(queen.class, "\u265B");
            put(king.class, "\u265A");  
        }
    };

    public chessgamegui() {
        setTitle("Chess");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        cardLayout = new CardLayout();
        mainContainer = new JPanel(cardLayout);

        JPanel startMenuPanel = createStartMenuPanel();
        mainContainer.add(startMenuPanel, "MENU");

        JPanel gameScreenPanel = createGameScreenPanel();
        mainContainer.add(gameScreenPanel, "GAME");

        add(mainContainer);
        addGameResetOption();

        cardLayout.show(mainContainer, "MENU"); //show main menu first

        pack();
        setMinimumSize(new Dimension(712, 560));

        JPanel glassPane = (JPanel) getGlassPane(); //glass pane for drawing pieces across entire window
        glassPane.setLayout(null);
        glassPane.setVisible(true);

        dragPieceLabel = new JLabel("", SwingConstants.CENTER);
        dragPieceLabel.setFont(new Font("Segoe UI Symbol", Font.PLAIN, 42));
        dragPieceLabel.setVisible(false);
        glassPane.add(dragPieceLabel);

        setVisible(true);
    }

    private void initializeBoard(JPanel boardPanel) {
        this.boardPanel = boardPanel;

        MouseAdapter boardMouseAdapter = new MouseAdapter() { //handling mouse inputs on squares
            @Override
            public void mousePressed(MouseEvent e) { //when clicking
                if (isAiTurn() || isAiThinking) return;

                Point boardPoint = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), boardPanel);
                int uiCol = (boardPoint.x * 8) / boardPanel.getWidth();
                int uiRow = (boardPoint.y * 8) / boardPanel.getHeight();
                if (uiRow < 0 || uiRow >= 8 || uiCol < 0 || uiCol >= 8) return;

                int boardRow = toBoardCoord(uiRow);
                int boardCol = toBoardCoord(uiCol);
                Piece clickedPiece = game.getBoard().getPiece(boardRow, boardCol);

                //if clicking on your own pieces start the drag
                if (clickedPiece != null && clickedPiece.getColor() == game.getCurrentPlayerColor()) {
                    dragStartPos = new position(boardRow, boardCol);
                } else {
                    dragStartPos = null;
                }

                //enable click selection highlights, allows normal click movements
                handleSquareClick(boardRow, boardCol);
            }

            @Override
            public void mouseDragged(MouseEvent e) { //on drag
                if (dragStartPos == null || isAiTurn() || isAiThinking) return; //stop when ai's turn or haven't click on your pieces

                if (!isDragging) { //starting to drag
                    isDragging = true;
                    Piece p = game.getBoard().getPiece(dragStartPos.getRow(), dragStartPos.getColumn()); //get the piece at the drag location
                    if (p != null) { //if clicked on a valid piece, create the matching label to show a dragged piece
                        dragPieceLabel.setText(pieceUnicodeMap.get(p.getClass()));
                        dragPieceLabel.setForeground(p.getColor() == piececolor.WHITE ? Color.WHITE : Color.BLACK);
                        dragPieceLabel.setSize(64, 64);
                        dragPieceLabel.setVisible(true);

                        //hide the original unmoved piece while moving the dragged piece
                        squares[toBoardCoord(dragStartPos.getRow())][toBoardCoord(dragStartPos.getColumn())]
                            .clearPieceSymbol();
                    }
                }
                Point glassPoint = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), getGlassPane()); //hover the piece on the point of the glass where the mouse is
                dragPieceLabel.setLocation(glassPoint.x - 32, glassPoint.y - 32);
            }

            @Override
            public void mouseReleased(MouseEvent e) { //on  drop
                if (!isDragging) {//reset if not dragging
                    dragStartPos = null;
                    return;
                }

                //stop dragging/showing dragged piece
                isDragging = false;
                dragPieceLabel.setVisible(false);

                //get the square position where the drop was
                Point boardPoint = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), boardPanel);
                int uiCol = (boardPoint.x * 8) / boardPanel.getWidth();
                int uiRow = (boardPoint.y * 8) / boardPanel.getHeight();

                //if on the board
                if (boardPoint.x >= 0 && boardPoint.y >= 0 && uiRow >= 0 && uiRow < 8 && uiCol >= 0 && uiCol < 8) {
                    int targetRow = toBoardCoord(uiRow);
                    int targetCol = toBoardCoord(uiCol);

                    //check to see if hovering over a new square when releasing to handle movement
                    if (dragStartPos != null &&
                        (targetRow != dragStartPos.getRow() || targetCol != dragStartPos.getColumn())) {
                        handleSquareClick(targetRow, targetCol);
                    } else { //same square, reset
                        refreshBoard();
                    }
                } else { //off the board, reset
                    clearHighlights();
                    refreshBoard();
                }
                dragStartPos = null;
            }
        };

        //for each square on the board create the component with the listeners
        for (int row = 0; row < squares.length; row++) {
            for (int col = 0; col < squares[row].length; col++) {
                ChessSquareComponent square  = new  ChessSquareComponent(row, col);
                boardPanel.add(square);
                square.addMouseListener(boardMouseAdapter);
                square.addMouseMotionListener(boardMouseAdapter);
                squares[row][col] = square;
            }
        }

        refreshBoard();
    }

    private void refreshBoard() {
        chessboard board = game.getBoard();
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece piece = board.getPiece(toBoardCoord(row), toBoardCoord(col));
                if (piece != null) {
                    String symbol = pieceUnicodeMap.get(piece.getClass());
                    Color color = (piece.getColor() == piececolor.WHITE) ? Color.WHITE : Color.BLACK;
                    squares[row][col].setPieceSymbol(symbol, color);
                } else {
                    squares[row][col].clearPieceSymbol();
                }
            }
        }
    }

    private void handleSquareClick(int row, int col) {
        if (isAiTurn() || isAiThinking) return; //disallow user interaction while ai is playing

        boolean moveResult = game.handleSquareSelection(row, col);
        clearHighlights();
        if (moveResult) { //if move went through
            refreshBoard();
            position endPos = new position(row, col);
            if (game.isPromotionMove(endPos)) { //if moved to a promotion row with pawn
                String[] options = {"Queen", "Rook", "Bishop", "Knight"};
                int choiceIndex = JOptionPane.showOptionDialog(
                    this,
                    "Choose a piece for pawn promotion:",
                    "Pawn Promotion",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.PLAIN_MESSAGE,
                    null,
                    options,
                    options[0]
                );

                String choice = (choiceIndex >= 0) ? options[choiceIndex] : "Queen"; //default option
                game.promotePawn(endPos, choice); //promote to choice
                refreshBoard(); // redraw with the newly promoted piece icon
            }
            updateMoveHistory();
            playLatestMoveSound();
            updateStatusBar();
            checkGameState();
            checkGameOver();

            triggerAiMove(); //move made, next turn allow ai to move

        } else if (game.isPieceSelected()) {
            highlightLegalMoves(new position(row, col));
        }
        refreshBoard();
    }

    private void checkGameState() {
        piececolor currentPlayer = game.getCurrentPlayerColor();
        boolean inCheck = game.isCheck(currentPlayer);

        if (inCheck) {
            JOptionPane.showMessageDialog(this, currentPlayer + " is in check");
        }
    }

    private void highlightLegalMoves(position position) {
        List<position> legalMoves = game.getLegalMovesForPieceAt(position);
        for (position move : legalMoves) {
            squares[toBoardCoord(move.getRow())][toBoardCoord(move.getColumn())].setBackground(new Color(80, 235, 30));
        }
    }

    private void clearHighlights() { //change board colors back to normal
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                squares[row][col].setBackground((row + col) % 2 == 0 ? new Color(227,217,207) : new Color(45,60,115));
            }
        }

        //highlighting the last move made
        position lastStart = game.getLastMoveStart();
        position lastEnd = game.getLastMoveEnd();
        Color lastMoveColor = new Color(120, 185, 130);

        if (lastStart != null) {
            squares[toBoardCoord(lastStart.getRow())][toBoardCoord(lastStart.getColumn())]
                .setBackground(lastMoveColor);
        }
        if (lastEnd != null) {
            squares[toBoardCoord(lastEnd.getRow())][toBoardCoord(lastEnd.getColumn())]
                .setBackground(lastMoveColor);
        }

        //look for checks and highlight checked king
        piececolor currentTurn = game.getCurrentPlayerColor();
        if (game.isCheck(currentTurn)) {
            position kingPos = game.findKingPosition(currentTurn);
            if (kingPos != null) {
                squares[toBoardCoord(kingPos.getRow())][toBoardCoord(kingPos.getColumn())]
                    .setBackground(new Color(220, 75, 75));
            }
        }
    }

    private void addGameResetOption() {
        JMenuBar menuBar = new JMenuBar();
        JMenu gameMenu = new JMenu("Game");

        JMenuItem quickResetItem = new JMenuItem("Restart Match");
        quickResetItem.addActionListener(e -> startNewGameFromMenu()); //restarts with same settings

        JMenuItem menuItem = new JMenuItem("Main Menu");
        menuItem.addActionListener(e -> returnToStartMenu()); //goes back to color/AI selection

        JMenuItem undoItem = new JMenuItem("Undo Move");
        undoItem.setAccelerator(KeyStroke.getKeyStroke("control Z")); //shortcut
        undoItem.addActionListener(e -> handleUndo());

        gameMenu.add(undoItem);
        gameMenu.add(quickResetItem);
        gameMenu.add(menuItem);
        menuBar.add(gameMenu);
        setJMenuBar(menuBar);
    }

    private void returnToStartMenu() {
        isAiThinking = false;
        game.resetGame();
        clearHighlights();
        cardLayout.show(mainContainer, "MENU");
    }

    private void resetGame() {
        game.resetGame();
        clearHighlights();
        updateMoveHistory();
        updateStatusBar();
        refreshBoard();
    }

    private void checkGameOver() {
        piececolor currentColor = game.getCurrentPlayerColor();
        String message = null;

        if (game.isCheckmate(currentColor)) {
            String winner = (currentColor == piececolor.WHITE) ? "Black" : "White";
            message = "Checkmate! " + winner + " wins! Play again?";
        } else if (game.isStalemate(currentColor)) {
            message = "Draw by Stalemate! Play again?";
        } else if (game.isInsufficientMaterial()) {
            message = "Draw by Insufficient Material! Play again?";
        } else if (game.isFiftyMoveRule()) {
            message = "Draw by 50-Move Rule! Play again?";
        } else if (game.isThreefoldRepetition()) {
            message = "Draw by Threefold Repetition! Play again?";
        }

        if (message != null) {
            int response = JOptionPane.showConfirmDialog(this, message, "Game Over", JOptionPane.YES_NO_OPTION);
            if (response == JOptionPane.YES_OPTION) {
                returnToStartMenu();
            } else {
                System.exit(0);
            }
        }
    }

    private void updateMoveHistory() {
        List<String> moves = game.getMoveHistory();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < moves.size(); i += 2) {
            int moveNumber = (i / 2) + 1;
            String whiteMove = moves.get(i);
            String blackMove = (i + 1 < moves.size()) ? moves.get(i + 1) : "";
            sb.append(String.format("%2d. %-8s %s%n", moveNumber, whiteMove, blackMove));
        }
        moveHistoryArea.setText(sb.toString());
        moveHistoryArea.setCaretPosition(moveHistoryArea.getDocument().getLength());
        updateUndoButtonState();
    }

    private void updateStatusBar() {
        String currentTurn = (game.getCurrentPlayerColor() == piececolor.WHITE) ? "White" : "Black"; //updating turn
        turnLabel.setText("Turn: " + currentTurn);

        //list of icons form captured pieces
        StringBuilder whiteIcons = new StringBuilder();
        for (Piece p : game.getWhiteCapturedPieces()) {
            whiteIcons.append(pieceUnicodeMap.get(p.getClass()));
        }
        StringBuilder blackIcons = new StringBuilder();
        for (Piece p : game.getBlackCapturedPieces()) {
            blackIcons.append(pieceUnicodeMap.get(p.getClass()));
        }

        //material advantage
        int advantage = game.getMaterialAdvantage();
        String whiteAdvText = (advantage > 0) ? " (+" + advantage + ")" : "";
        String blackAdvText = (advantage < 0) ? " (+" + Math.abs(advantage) + ")" : "";

        whiteCapturesLabel.setText("White: " + whiteIcons + whiteAdvText);
        blackCapturesLabel.setText("Black: " + blackIcons + blackAdvText);
    }

    private int toBoardCoord(int uiIndex) {
        return playAsBlack ? 7 - uiIndex : uiIndex;
    }

    private JPanel createStartMenuPanel() {
        JPanel menuPanel = new JPanel(new GridBagLayout());
        menuPanel.setBackground(new Color(45, 60, 115));

        JPanel cardBox = new JPanel(new GridLayout(5, 1, 12, 12)); //4 rows
        cardBox.setBorder(BorderFactory.createEmptyBorder(30, 40, 30, 40));
        cardBox.setBackground(new Color(227, 217, 207));

        JLabel titleLabel = new JLabel("CHESS", SwingConstants.CENTER);
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 28));

        JPanel colorRow = new JPanel(new GridLayout(1, 2, 10, 0));
        colorRow.setOpaque(false);
        colorRow.add(new JLabel("Play as:"));
        colorBox = new JComboBox<>(new String[]{"White", "Black"});
        colorRow.add(colorBox);

        JPanel opponentRow = new JPanel(new GridLayout(1, 2, 10, 0));
        opponentRow.setOpaque(false);
        opponentRow.add(new JLabel("Opponent:"));
        opponentBox = new JComboBox<>(new String[]{"2 Players (Local)", "vs. Computer (AI)"});
        opponentRow.add(opponentBox);

        JPanel difficultyRow = new JPanel(new GridLayout(1, 2, 10, 0));
        difficultyRow.setOpaque(false);
        JLabel difficultyLabel = new JLabel("AI Difficulty:");
        difficultyBox = new JComboBox<>(new String[]{"Easy (Depth 1)", "Medium (Depth 3)", "Hard (Depth 5)", "Very Hard (Depth 7)"});
        difficultyBox.setSelectedIndex(1); // default option 2, medium
        difficultyBox.setEnabled(false);   //shouldn't be shown by default with local option
        difficultyLabel.setEnabled(false);

        difficultyRow.add(difficultyLabel);
        difficultyRow.add(difficultyBox);

        opponentBox.addActionListener(e -> {
            boolean isAiSelected = opponentBox.getSelectedIndex() == 1;
            difficultyBox.setEnabled(isAiSelected);
            difficultyLabel.setEnabled(isAiSelected);
        });

        JButton startButton = new JButton("Start Game");
        startButton.setFont(new Font("SansSerif", Font.BOLD, 16));
        startButton.addActionListener(e -> startNewGameFromMenu());

        cardBox.add(titleLabel);
        cardBox.add(colorRow);
        cardBox.add(opponentRow);
        cardBox.add(difficultyRow);
        cardBox.add(startButton);

        menuPanel.add(cardBox);
        return menuPanel;
    }

    private JPanel createGameScreenPanel() {

        JPanel boardWithCoordsPanel = new JPanel(new BorderLayout());
        //boardWithCoordsPanel.setBackground(new Color(90, 60, 115));

        JPanel gamePanel = new JPanel(new BorderLayout());

        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));

        turnLabel = new JLabel("Turn: White", SwingConstants.CENTER);
        turnLabel.setFont(new Font("SansSerif", Font.BOLD, 16));

        whiteCapturesLabel = new JLabel("White captures: ");
        blackCapturesLabel = new JLabel("Black captures: ");

        JPanel capturesPanel = new JPanel(new GridLayout(2, 1));
        capturesPanel.add(whiteCapturesLabel);
        capturesPanel.add(blackCapturesLabel);

        topBar.add(turnLabel, BorderLayout.WEST);
        topBar.add(capturesPanel, BorderLayout.EAST);
        gamePanel.add(topBar, BorderLayout.NORTH);

        //left column nums
        JPanel rankPanel = new JPanel(new GridLayout(8, 1));
        rankPanel.setPreferredSize(new Dimension(24, 512));
        rankPanel.setOpaque(false);
        for (int i = 0; i < 8; i++) {
            rankLabels[i] = new JLabel("", SwingConstants.CENTER);
            rankLabels[i].setForeground(new Color(90, 60, 115));
            rankLabels[i].setFont(new Font("SansSerif", Font.BOLD, 13));
            rankPanel.add(rankLabels[i]);
        }

        //bottom row letters
        JPanel filePanel = new JPanel(new GridLayout(1, 8));
        filePanel.setPreferredSize(new Dimension(512, 24));
        filePanel.setOpaque(false);
        for (int i = 0; i < 8; i++) {
            fileLabels[i] = new JLabel("", SwingConstants.CENTER);
            fileLabels[i].setForeground(new Color(90, 60, 115));
            fileLabels[i].setFont(new Font("SansSerif", Font.BOLD, 13));
            filePanel.add(fileLabels[i]);
        }

        //adjusting letter spacing
        JPanel bottomBar = new JPanel(new BorderLayout());
        bottomBar.setOpaque(false);
        JLabel cornerSpacer = new JLabel();
        cornerSpacer.setPreferredSize(new Dimension(24, 24));
        bottomBar.add(cornerSpacer, BorderLayout.WEST);
        bottomBar.add(filePanel, BorderLayout.CENTER);

        JPanel boardPanel = new JPanel(new GridLayout(8, 8));
        boardPanel.setPreferredSize(new Dimension(512, 512));
        initializeBoard(boardPanel);
        boardWithCoordsPanel.add(rankPanel, BorderLayout.WEST);
        boardWithCoordsPanel.add(boardPanel, BorderLayout.CENTER);
        boardWithCoordsPanel.add(bottomBar, BorderLayout.SOUTH);
        gamePanel.add(boardWithCoordsPanel, BorderLayout.CENTER);

        moveHistoryArea = new JTextArea(20, 18);
        moveHistoryArea.setEditable(false);
        moveHistoryArea.setFont(new Font("Monospaced", Font.PLAIN, 14));

        JScrollPane scrollPane = new JScrollPane(moveHistoryArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Move History"));

        undoButton = new JButton("Undo Move");
        undoButton.setFont(new Font("SansSerif", Font.BOLD, 14));
        undoButton.setFocusPainted(false);
        undoButton.setEnabled(false); //disabled by default, no moves made
        undoButton.addActionListener(e -> handleUndo());

        JPanel rightPanel = new JPanel(new BorderLayout(0, 6));
        rightPanel.setPreferredSize(new Dimension(200, 512));
        rightPanel.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        rightPanel.add(scrollPane, BorderLayout.CENTER);
        rightPanel.add(undoButton, BorderLayout.SOUTH);

        gamePanel.add(rightPanel, BorderLayout.EAST);

        return gamePanel;
    }

    private void startNewGameFromMenu() {
        playAsBlack = colorBox.getSelectedIndex() == 1;
        vsAi = opponentBox.getSelectedIndex() == 1;

        if (vsAi) {
            int selectedDepth = switch (difficultyBox.getSelectedIndex()) {
            case 0 -> 1; //easy
            case 1 -> 3; //med
            case 2 -> 5; //hard
            case 3 -> 7; //very hard
            default -> 3;
        };
            game.setDepth(selectedDepth);
        }

        isAiThinking = false;
        game.resetGame();
        updateCoordinateLabels();
        clearHighlights();
        updateMoveHistory();
        updateStatusBar();
        refreshBoard();

        cardLayout.show(mainContainer, "GAME"); //move to game screen

        if (vsAi && playAsBlack) { //start an ai move first if ai is white
            triggerAiMove();
        }
    }

    private boolean isAiTurn() {
        if (!vsAi) return false;
        piececolor currentTurn = game.getCurrentPlayerColor();
        return (playAsBlack && currentTurn == piececolor.WHITE)
            || (!playAsBlack && currentTurn == piececolor.BLACK);
    }

    private void triggerAiMove() {
        if (!isAiTurn() || isAiThinking) return;

        isAiThinking = true;
        updateUndoButtonState();
        turnLabel.setText("Turn: " + ((game.getCurrentPlayerColor() == piececolor.WHITE) ? "White" : "Black") + " AI is thinking...");

        javax.swing.Timer aiTimer = new javax.swing.Timer(300, e -> {
            if (!isAiTurn()) {
                isAiThinking = false;
                return;
            } //safety check in case restarting during delay window

           SwingWorker<Boolean, Void> worker = new SwingWorker<>() {
                @Override
                protected Boolean doInBackground() {
                    // Runs on a background worker thread (do NOT touch Swing components here!)
                    return game.makeAiMove();
                }

                @Override
                protected void done() {
                    // Runs back on the Swing Event Dispatch Thread (safe to update UI)
                    isAiThinking = false;
                    try {
                        if (get()) {
                            refreshBoard();
                            updateMoveHistory();
                            clearHighlights();
                            playLatestMoveSound();
                            updateStatusBar();
                            checkGameState();
                            checkGameOver();
                        }
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
            };
            worker.execute();
        });
        aiTimer.setRepeats(false);
        aiTimer.start();
    }

    private void updateCoordinateLabels() {
        for (int i = 0; i < 8; i++) {
            int boardRow = toBoardCoord(i);
            int boardCol = toBoardCoord(i);

            rankLabels[i].setText(String.valueOf(8 - boardRow));
            fileLabels[i].setText(String.valueOf((char) ('a' + boardCol)));
        }
    }

    private void playLatestMoveSound() {
        List<String> moves = game.getMoveHistory();
        if (moves.isEmpty()) return;

        String lastMove = moves.get(moves.size() - 1);
        soundPlayer.playMoveSound(lastMove);
    }

    private void handleUndo() {
        if (isAiThinking) return; //don't allow undos mid search

        if (vsAi) { //if playing against an ai, undo its turn and your move
            if (playAsBlack && game.getMoveHistory().size() < 2) { //soft lock prevention
                return;
            }
            if (isAiTurn()) {
                game.undoLastMove();
                playLatestMoveSound();
            } else {
                game.undoLastMove();
                game.undoLastMove();
                playLatestMoveSound();
            }
        } else {
            game.undoLastMove();
            playLatestMoveSound();
        }

        clearHighlights();
        updateMoveHistory();
        updateStatusBar();
        refreshBoard();

        if (isAiTurn()) { //soft lock prevention
            triggerAiMove();
        }
    }

    private void updateUndoButtonState() {
        if (undoButton == null) return;

        if (isAiThinking) {
            undoButton.setEnabled(false);
        } else if (vsAi && playAsBlack) {
            //dont allow undos as black if you haven't responded to the ai yet
            undoButton.setEnabled(game.getMoveHistory().size() >= 2);
        } else {
            undoButton.setEnabled(game.canUndo());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(chessgamegui::new);
    }
}
