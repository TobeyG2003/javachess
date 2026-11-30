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
    private boolean playAsBlack = false;
    private boolean vsAi = false;
    private boolean isAiThinking = false;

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
        setVisible(true);
    }

    private void initializeBoard(JPanel boardPanel) {
        for (int row = 0; row < squares.length; row++) {
            for (int col = 0; col < squares[row].length; col++) {
                final int finalRow = row;
                final int finalCol = col;
                ChessSquareComponent square  = new  ChessSquareComponent(row, col);
                square.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        handleSquareClick(toBoardCoord(finalRow), toBoardCoord(finalCol));
                    }

                });
                boardPanel.add(square);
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
        quickResetItem.addActionListener(e -> startNewGameFromMenu()); // restarts with same settings

        JMenuItem menuItem = new JMenuItem("Main Menu");
        menuItem.addActionListener(e -> returnToStartMenu()); // goes back to color/AI selection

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
        difficultyBox = new JComboBox<>(new String[]{"Easy (Depth 1)", "Medium (Depth 3)", "Hard (Depth 4)"});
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
        scrollPane.setPreferredSize(new Dimension(200, 512));
        gamePanel.add(scrollPane, BorderLayout.EAST);

        return gamePanel;
    }

    private void startNewGameFromMenu() {
        playAsBlack = colorBox.getSelectedIndex() == 1;
        vsAi = opponentBox.getSelectedIndex() == 1;

        if (vsAi) {
            int selectedDepth = switch (difficultyBox.getSelectedIndex()) {
            case 0 -> 1; //easy
            case 1 -> 3; //med
            case 2 -> 4; //hard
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

    public static void main(String[] args) {
        SwingUtilities.invokeLater(chessgamegui::new);
    }
}
