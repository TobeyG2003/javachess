
import pieces.*;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashMap;

public class chessgame {
    private chessboard board;
    private boolean whiteTurn = true;
    private position selectedPosition;
    private position enPassPosition = null;
    private int halfMoveClock = 0;
    private List<Piece> whiteCapturedPieces = new ArrayList<>();
    private List<Piece> blackCapturedPieces = new ArrayList<>();
    private List<String> moveHistory = new ArrayList<>();
    private Map<String, Integer> positionHistory = new HashMap<>();
    private int searchDepth = 1;
    private position lastMoveStart = null;
    private position lastMoveEnd = null;
    private final java.util.Deque<MoveState> undoStack = new java.util.ArrayDeque<>();

    public chessgame() {
        this.board = new chessboard();
    }

    public boolean makeMove(position start, position end) {
        Piece movingPiece = board.getPiece(start.getRow(), start.getColumn());
        if (movingPiece == null || movingPiece.getColor() != (whiteTurn ? piececolor.WHITE : piececolor.BLACK)) {
            return false; //no piece on position or not your turn
        }

        if (movingPiece.isValidMove(end, board.getBoard()) && !wouldBeCheck(movingPiece.getColor(), start, end)) { //check legality
             //check for checks/threatened spaces for castling
            MoveState preMoveState = new MoveState(this);

            if (movingPiece instanceof king && Math.abs(start.getColumn() - end.getColumn()) == 2) {
                int row = start.getRow();
                int step = (end.getColumn() - start.getColumn()) / 2; // +1 kingside, -1 queenside
                position passThrough = new position(row, start.getColumn() + step);

                //check if spaces are threatened
                if (isCheck(getCurrentPlayerColor()) ||
                    wouldBeCheck(movingPiece.getColor(), start, passThrough)) {
                    return false;
                }

                //move the rook
                if (step > 0) { // king rook moves col 7 -> 5
                    if (board.getPiece(row, 7) instanceof rook movedRook) {
                        movedRook.setMoved(true);
                    }
                    board.movePiece(new position(row, 7), new position(row, 5));
                } else { // queen rook moves col 0 -> 3
                    if (board.getPiece(row, 0) instanceof rook movedRook) {
                        movedRook.setMoved(true);
                    }
                    board.movePiece(new position(row, 0), new position(row, 3));
                }
            }

            boolean isCapture = board.getPiece(end.getRow(), end.getColumn()) != null
             || (movingPiece instanceof pawn && start.getColumn() != end.getColumn());
            String san = buildSanMove(movingPiece, start, end, isCapture);

            if (enPassPosition != null) { //enpass opportunity exists
                if (movingPiece instanceof pawn && //moving piece is a pawn
                    (end.getRow() + (whiteTurn ? 1 : -1)) == enPassPosition.getRow() && //end row is above the enpass position
                    end.getColumn() == enPassPosition.getColumn()) {
                    Piece enPassPawn = board.getPiece(enPassPosition.getRow(), enPassPosition.getColumn());
                    if (whiteTurn) {
                        whiteCapturedPieces.add(enPassPawn);
                    } else {
                        blackCapturedPieces.add(enPassPawn);
                    }  //same column though
                    board.setPiece(enPassPosition.getRow(), enPassPosition.getColumn(), null); //remove/capture piece
                    isCapture = false;
                }
                if (board.getPiece(enPassPosition.getRow(), enPassPosition.getColumn()) instanceof pawn oldPawn) { //if the pawn didnt get captured this move
                    oldPawn.setEnPassant(false); //disallow enpass
                }
            enPassPosition = null; //remove enpass flag
            }

            if (movingPiece instanceof pawn movedPawn && Math.abs(start.getRow() - end.getRow()) == 2) { //if a pawn moves into an enpass position
                movedPawn.setEnPassant(true); //enable enpass on that pawn
                enPassPosition = end; //mark the enpass position
            } else if (movingPiece instanceof pawn movedPawn) { //pawn that didn't move into enpass
                movedPawn.setEnPassant(false); //disable
            }

            if (movingPiece instanceof king movedKing) {
                movedKing.setMoved(true);
            } else if (movingPiece instanceof rook movedRook) {
                movedRook.setMoved(true);
            }

            if (movingPiece instanceof pawn || isCapture) {
                halfMoveClock = 0;
            } else {
                halfMoveClock++;
            }

            if (isCapture) {
                if (whiteTurn) {
                    whiteCapturedPieces.add(board.getPiece(end.getRow(), end.getColumn()));
                } else {
                    blackCapturedPieces.add(board.getPiece(end.getRow(), end.getColumn()));
                }
            }

            board.movePiece(start, end);
            whiteTurn = !whiteTurn;

            if (!isPromotionMove(end)) {
                piececolor opponentColor = getCurrentPlayerColor();
                if (isCheckmate(opponentColor)) {
                    san += "#";
                } else if (isCheck(opponentColor)) {
                    san += "+";
                }
            }
            moveHistory.add(san);

            String key = getPositionKey();
            positionHistory.put(key, positionHistory.getOrDefault(key, 0) + 1);
            preMoveState.positionKeyToDecrement = key;
            undoStack.push(preMoveState);
            lastMoveStart = start;
            lastMoveEnd = end;
            return true;
        }
        return false;
    }

    public boolean isCheck(piececolor color) {
        position kingPosition = findKingPosition(color);
        for (int row = 0; row < board.getBoard().length; row++) { //check every space on board
            for (int column = 0;  column < board.getBoard()[row].length; column++)  {
                Piece piece = board.getPiece(row, column);
                if (piece != null && piece.getColor() != color) { //if piece is opposite color and can move on king
                    if (piece.isValidMove(kingPosition, board.getBoard())) {
                        return true; //piece is has king in check
                    }
                }
            }
        }
        return false; 
    }

    public boolean isCheckmate(piececolor color) {
        return isCheck(color) && !hasAnyLegalMoves(color);
    }

    public boolean isDraw(piececolor currentTurnColor) {
        return isStalemate(currentTurnColor)
            || isInsufficientMaterial()
            || isFiftyMoveRule()
            || isThreefoldRepetition();
    }

    public boolean isStalemate(piececolor color) {
        return !isCheck(color) && !hasAnyLegalMoves(color);
    }

    private boolean hasAnyLegalMoves(piececolor color) {
        for (int row = 0; row < board.getBoard().length; row++) {
            for (int column = 0; column < board.getBoard()[row].length; column++) {
                Piece piece = board.getPiece(row, column);
                if (piece != null && piece.getColor() == color
                        && !getLegalMovesForPieceAt(new position(row, column)).isEmpty()) {
                    return true; // At least one legal move exists
                }
            }
        }
        return false; // No legal moves for any piece
    }

    public boolean isInsufficientMaterial() {
        List<Piece> whiteMinors = new ArrayList<>(); //list of knights + bishops
        List<Piece> blackMinors = new ArrayList<>();
        int whiteBishopSquareColor = -1; //determine matching colors
        int blackBishopSquareColor = -1;

        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) { //check every square
                Piece p = board.getPiece(row, col);
                if (p == null || p instanceof king) continue; //ignore empty spaces or kings

                
                if (p instanceof pawn || p instanceof rook || p instanceof queen) { //pawns, rooks, queens are viable checkmates
                    return false;
                }

                if (p.getColor() == piececolor.WHITE) { //if its a white bishop/knight
                    whiteMinors.add(p);
                    if (p instanceof bishop) whiteBishopSquareColor = (row + col) % 2; //for comparing square colors in event of bishop 1v1
                } else { //if black piece
                    blackMinors.add(p);
                    if (p instanceof bishop) blackBishopSquareColor = (row + col) % 2;
                }
            }
        }

        
        if (whiteMinors.size() <= 1 && blackMinors.isEmpty()) return true; //checking scenarios of king + 1 minor piece vs king or no other pieces
        if (blackMinors.size() <= 1 && whiteMinors.isEmpty()) return true;

        //king + bishop vs king + bishop
        if (whiteMinors.size() == 1 && blackMinors.size() == 1 //same color bishops cant win
                && whiteMinors.get(0) instanceof bishop
                && blackMinors.get(0) instanceof bishop) {
            return whiteBishopSquareColor == blackBishopSquareColor;
        }

        return false;
    }

    public boolean isFiftyMoveRule() {
        return halfMoveClock >= 100;
    }

    public boolean isThreefoldRepetition() {
        return positionHistory.getOrDefault(getPositionKey(), 0) >= 3;
    }

    private String getPositionKey() {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) {
                Piece p = board.getPiece(r, c);
                if (p == null) {
                    sb.append('.');
                } else {
                    char ch = p.getClass().getSimpleName().charAt(0);
                    if (p instanceof knight) ch = 'n'; // avoid collision with 'k' (king)
                    sb.append(p.getColor() == piececolor.WHITE ? Character.toUpperCase(ch) : ch);
                }
            }
        }
        sb.append(whiteTurn ? 'W' : 'B');
        if (enPassPosition != null) {
            sb.append(enPassPosition.getRow()).append(enPassPosition.getColumn());
        }
        return sb.toString();
    }

    private boolean wouldBeCheck(piececolor color, position currentPos, position newPosition) {
        Piece movingPiece = board.getPiece(currentPos.getRow(), currentPos.getColumn());
        Piece temp = board.getPiece(newPosition.getRow(), newPosition.getColumn());

        // en passant check
        Piece enPassCaptured = null;
        boolean isEnPassant = movingPiece instanceof pawn
         && currentPos.getColumn() != newPosition.getColumn()
         && temp == null;

        if (isEnPassant) {
            enPassCaptured = board.getPiece(currentPos.getRow(), newPosition.getColumn());
            board.setPiece(currentPos.getRow(), newPosition.getColumn(), null);
        }

        //simulate the move
        board.setPiece(newPosition.getRow(), newPosition.getColumn(), movingPiece);
        board.setPiece(currentPos.getRow(), currentPos.getColumn(), null);

        boolean inCheck = isCheck(color);

        //undo the move
        board.setPiece(currentPos.getRow(), currentPos.getColumn(), movingPiece);
        board.setPiece(newPosition.getRow(), newPosition.getColumn(), temp);

        if (isEnPassant) {
            board.setPiece(currentPos.getRow(), newPosition.getColumn(), enPassCaptured);
        }

        return inCheck;
    }

    private boolean isPositionOnBoard(position position) {
      return position.getRow() >= 0 && position.getRow() < board.getBoard().length &&
              position.getColumn() >= 0 && position.getColumn() < board.getBoard()[0].length;

    }

    public position findKingPosition(piececolor color) {
        for (int row = 0; row < board.getBoard().length; row++) { //check every space on the board to find king  
          for (int col = 0; col < board.getBoard()[row].length; col++) {
              Piece piece = board.getPiece(row, col);
              if (piece instanceof king && piece.getColor() == color) {
                  return new position(row, col);
              }
          }
      }
      throw new RuntimeException("Error: King not found");
    }

    public chessboard getBoard() {
        return this.board;
    }

    public void resetGame() {
        undoStack.clear();
        this.board = new chessboard();
        this.whiteTurn = true;
        this.enPassPosition = null;
        this.positionHistory.clear();
        this.halfMoveClock = 0;
        this.moveHistory.clear();
        this.whiteCapturedPieces.clear();
        this.blackCapturedPieces.clear();
        this.lastMoveStart = null;
        this.lastMoveEnd = null;
    }

    public piececolor getCurrentPlayerColor() {
        return whiteTurn ? piececolor.WHITE : piececolor.BLACK;
    }

    public boolean isPieceSelected() {
        return selectedPosition != null;
    }

    public boolean handleSquareSelection(int row, int col) {
        if (selectedPosition == null) {
            Piece selectedPiece = board.getPiece(row, col);
            if (selectedPiece != null && selectedPiece.getColor() == (whiteTurn ? piececolor.WHITE  : piececolor.BLACK)) { //if your own piece was selected
                selectedPosition = new position(row, col);
                return false; //for marking selection but no action
            }
        } else { //selected not null -> piece has already been selected and now is taking action
            Piece selectedPiece = board.getPiece(row,col);
            if (selectedPiece != null && board.getPiece(selectedPosition.getRow(), selectedPosition.getColumn()) != selectedPiece 
             && selectedPiece.getColor() == (whiteTurn ? piececolor.WHITE  : piececolor.BLACK)) { //if selecting one piece after another
                selectedPosition = new position(row, col); //new mark, no action
                return false;
            }
            boolean moveMade = makeMove(selectedPosition, new position(row, col)); //try to move, return if it was valid
            selectedPosition = null; //reset selection
            return moveMade;
        }
        return false; //no piece, or no move made
    }

    public List<position> getLegalMovesForPieceAt(position position) {
        Piece selectedPiece = board.getPiece(position.getRow(), position.getColumn());
        if (selectedPiece == null) return new ArrayList<>();

        List<position> legalMoves = new ArrayList<>();
        switch (selectedPiece.getClass().getSimpleName()) {
            case "pawn":
                addPawnMoves(position, selectedPiece.getColor(), legalMoves);
                break;
            case "rook":
                addLineMoves(position, new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}, legalMoves);
                break;
            case "knight":
                addSingleMoves(position, new int[][]{{2, 1}, {2, -1}, {-2, 1}, {-2, -1}, {1, 2}, {-1, 2}, {1, -2}, {-1, -2}}, legalMoves);
                break;
            case "bishop":
                addLineMoves(position, new int[][]{{1, 1}, {-1, -1}, {1, -1}, {-1, 1}}, legalMoves);
                break;
            case "queen":
                addLineMoves(position, new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}, legalMoves);
                break;
            case "king":
                addKingMoves(position, new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}}, legalMoves);
                break;
        }
      return legalMoves;
    }

    private void addLineMoves(position position, int[][] directions, List<position> legalMoves) {
        for (int[] d : directions) {
            position newPos = new position(position.getRow() + d[0], position.getColumn() + d[1]);
            while (isPositionOnBoard(newPos)) {
                if (board.getPiece(newPos.getRow(), newPos.getColumn()) == null) { //no piece
                    if (!wouldBeCheck((board.getPiece(position.getRow(), position.getColumn()).getColor()), position, newPos)) {
                        legalMoves.add(new position(newPos.getRow(), newPos.getColumn()));
                    }
                    newPos = new position(newPos.getRow() + d[0], newPos.getColumn() + d[1]);
                } else {
                    if (board.getPiece(newPos.getRow(), newPos.getColumn()).getColor() != board.getPiece(position.getRow(), position.getColumn()).getColor()) { //opposing piece
                        if (!wouldBeCheck((board.getPiece(position.getRow(), position.getColumn()).getColor()), position, newPos)) {
                            legalMoves.add(newPos);
                        }
                    }
                    break;
                }
            }
        }
    }

    private void addSingleMoves(position position, int[][] moves, List<position> legalMoves) {
        for (int[] move : moves) {
            position newPos = new position(position.getRow() + move[0], position.getColumn() + move[1]);
            if (isPositionOnBoard(newPos) && (board.getPiece(newPos.getRow(), newPos.getColumn()) == null || board.getPiece(newPos.getRow(), newPos.getColumn()).getColor()
             != board.getPiece(position.getRow(), position.getColumn()).getColor())) { //if valid space and no/enemy piece
                if (!wouldBeCheck((board.getPiece(position.getRow(), position.getColumn()).getColor()), position, newPos)) {
                    legalMoves.add(newPos);
                }   
            }
        }

    }

    private void addKingMoves(position position, int[][] moves, List<position> legalMoves) {
        Piece kingPiece = board.getPiece(position.getRow(), position.getColumn());
        piececolor color = kingPiece.getColor();

        for (int[] move : moves) {
            position newPos = new position(position.getRow() + move[0], position.getColumn() + move[1]);
            if (isPositionOnBoard(newPos) && (board.getPiece(newPos.getRow(), newPos.getColumn()) == null || board.getPiece(newPos.getRow(), newPos.getColumn()).getColor()
             != board.getPiece(position.getRow(), position.getColumn()).getColor())) { //if valid space and no/enemy piece
                if (!wouldBeCheck((board.getPiece(position.getRow(), position.getColumn()).getColor()), position, newPos)) {
                    legalMoves.add(newPos);
                }   
            }
        }

        if (!isCheck(color)) {
        int row = position.getRow();
        int col = position.getColumn();

        // Check both kingside (+2) and queenside (-2)
        int[] castleCols = {col + 2, col - 2};
        for (int targetCol : castleCols) {
            position castlePos = new position(row, targetCol);
            if (isPositionOnBoard(castlePos) && kingPiece.isValidMove(castlePos, board.getBoard())) {
                int step = (targetCol - col) / 2; // +1 kingside, -1 queenside
                position passThrough = new position(row, col + step);

                if (!wouldBeCheck(color, position, passThrough) && !wouldBeCheck(color, position, castlePos)) {
                    legalMoves.add(castlePos);
                }
            }
        }
    }

    }

    private void addPawnMoves(position position, piececolor color, List<position> legalMoves) {
        int direction = color == piececolor.WHITE ? -1 : 1;
        position newPos = new position(position.getRow() + direction, position.getColumn());
        if (isPositionOnBoard(newPos) && board.getPiece(newPos.getRow(), newPos.getColumn()) == null) { //normal single move
            if (!wouldBeCheck(color, position, newPos)) {
                legalMoves.add(newPos);
            }
        }

        if ((color == piececolor.WHITE && position.getRow() == 6) || (color == piececolor.BLACK && position.getRow() == 1)) { //check if on starting color's respective square 
            newPos = new position(position.getRow() + 2 * direction, position.getColumn());
            position intermediatePos = new position(position.getRow() + direction, position.getColumn());
            if (isPositionOnBoard(newPos) && board.getPiece(newPos.getRow(), newPos.getColumn()) == null
            && board.getPiece(intermediatePos.getRow(), intermediatePos.getColumn()) == null) { //check if both squares in front are empty
                if (!wouldBeCheck(color, position, newPos)) {
                    legalMoves.add(newPos);
                }
            }
        }

        int[] captureCols = {position.getColumn() - 1, position.getColumn() + 1}; //left and right column
        for (int col : captureCols) { //each column
            newPos = new position(position.getRow() + direction, col); //diagonal
            if (!isPositionOnBoard(newPos)) {
                continue;
            }

            Piece targetPiece = board.getPiece(newPos.getRow(), newPos.getColumn());
            if (targetPiece != null && targetPiece.getColor() != color) { //normal diagonal capture
                if (!wouldBeCheck(color, position, newPos)) {
                    legalMoves.add(newPos);
                }
            } else if (targetPiece == null && enPassPosition != null //en passant capture
                    && position.getRow() == enPassPosition.getRow()
                    && col == enPassPosition.getColumn()) {
                Piece enPassPawn = board.getPiece(enPassPosition.getRow(), enPassPosition.getColumn());
                if (enPassPawn instanceof pawn targetPawn && targetPawn.getColor() != color && targetPawn.isEnPassant()) {
                    if (!wouldBeCheck(color, position, newPos)) {
                        legalMoves.add(newPos);
                    }
                }
            }
        }
    }

    public boolean isPromotionMove(position pos) { //check if a pawn was moved to end
        Piece p = board.getPiece(pos.getRow(), pos.getColumn());
        if (p instanceof pawn) {
            return (p.getColor() == piececolor.WHITE && pos.getRow() == 0) ||
                (p.getColor() == piececolor.BLACK && pos.getRow() == 7);
        }
        return false;
    }

    public void promotePawn(position pos, String choice) { //change the pawn to a promoted piece
        Piece p = board.getPiece(pos.getRow(), pos.getColumn());
        if (p == null) return;

        piececolor color = p.getColor();
        Piece promotedPiece = switch (choice) {
            case "Rook" -> new rook(color, pos);
            case "Bishop" -> new bishop(color, pos);
            case "Knight" -> new knight(color, pos);
            default -> new queen(color, pos); //if closed 
        };

        //shouldn't matter, prevents castle flag
        if (promotedPiece instanceof rook newRook) {
            newRook.setMoved(true);
        }

        board.setPiece(pos.getRow(), pos.getColumn(), promotedPiece);

        if (!moveHistory.isEmpty()) { //handle promotion syntax for history
            String promoLetter = choice.equals("Knight") ? "N" : choice.substring(0, 1);
            String updatedSan = moveHistory.get(moveHistory.size() - 1) + "=" + promoLetter;

            piececolor opponentColor = getCurrentPlayerColor();
            if (isCheckmate(opponentColor)) { //if promotion causes check/mate
                updatedSan += "#";
            } else if (isCheck(opponentColor)) {
                updatedSan += "+";
            }

            moveHistory.set(moveHistory.size() - 1, updatedSan);
        }
    }

    private String toAlgebraicSquare(position pos) {
        char file = (char) ('a' + pos.getColumn());
        int rank = 8 - pos.getRow();
        return "" + file + rank;
    }

    private String getPieceSanLetter(Piece p) {
        if (p instanceof knight) return "N";
        if (p instanceof bishop) return "B";
        if (p instanceof rook) return "R";
        if (p instanceof queen) return "Q";
        if (p instanceof king) return "K";
        return ""; // Pawns have no prefix letter
    }

    //for writing move history with multiple pieces of the same type capable of the samem move
    private String getDisambiguation(Piece movingPiece, position start, position end) {
        if (movingPiece instanceof pawn || movingPiece instanceof king) return "";  //no issues

        boolean sameFile = false;
        boolean sameRank = false;
        boolean conflict = false;

        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) { //look across board
                if (row == start.getRow() && column == start.getColumn()) continue; //ignore current space
                Piece other = board.getPiece(row, column);
                if (other != null
                        && other.getColor() == movingPiece.getColor()
                        && other.getClass() == movingPiece.getClass()) { //check if same team and piece type
                    if (getLegalMovesForPieceAt(new position(row, column)).contains(end)) { //check if the other piece can move to the same spot
                        conflict = true;
                        if (column == start.getColumn()) sameFile = true; //marking for distinctive col or row
                        if (row == start.getRow()) sameRank = true;
                    }
                }
            }
        }

        if (!conflict) return ""; //no issues
        char file = (char) ('a' + start.getColumn()); //get file and rank
        int rank = 8 - start.getRow();
        if (!sameFile) return "" + file; //return the appropriate distinction
        if (!sameRank) return "" + rank;
        return "" + file + rank;
    }

    private String buildSanMove(Piece movingPiece, position start, position end, boolean isCapture) { //build string for move history
        if (movingPiece instanceof king && Math.abs(start.getColumn() - end.getColumn()) == 2) { ///for castling
            return (end.getColumn() > start.getColumn()) ? "O-O" : "O-O-O";
        }

        String dest = toAlgebraicSquare(end);

        if (movingPiece instanceof pawn) { //pawn moves dont need letters
            if (isCapture) {
                char startFile = (char) ('a' + start.getColumn());
                return startFile + "x" + dest;
            }
            return dest;
        }

        //piece moves need letters
        String pieceLetter = getPieceSanLetter(movingPiece);
        String disambig = getDisambiguation(movingPiece, start, end);
        String captureMark = isCapture ? "x" : "";
        return pieceLetter + disambig + captureMark + dest;
    }

    public List<String> getMoveHistory() {
        return moveHistory;
    }

    public List<Piece> getWhiteCapturedPieces() {
        return whiteCapturedPieces;
    }

    public List<Piece> getBlackCapturedPieces() {
        return blackCapturedPieces;
    }

    public void setDepth(int depth) {
        this.searchDepth = depth;
    }

    public int getPieceValue(Piece p) {
        if (p instanceof pawn) return 1;
        if (p instanceof knight || p instanceof bishop) return 3;
        if (p instanceof rook) return 5;
        if (p instanceof queen) return 9;
        return 0;
    }

    public int getMaterialAdvantage() {
        int whiteOnBoard = 0;
        int blackOnBoard = 0;

        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                Piece p = board.getPiece(row, col);
                if (p == null) continue;

                if (p.getColor() == piececolor.WHITE) {
                    whiteOnBoard += getPieceValue(p);
                } else {
                    blackOnBoard += getPieceValue(p);
                }
            }
        }

        return whiteOnBoard - blackOnBoard;
    }

    public boolean makeAiMove() {
        piececolor aiColor = getCurrentPlayerColor();
        List<position[]> allMoves = getAllLegalMoves(aiColor);
        if (allMoves.isEmpty()) return false; //no moves

        java.util.Collections.shuffle(allMoves); //add some randomness amongst equal value moves

        sortMoves(allMoves);

        position[] bestMove = allMoves.get(0);
        int bestScore = Integer.MIN_VALUE;
        long startTime = System.currentTimeMillis();
        long timeLimitMs = 3000; //cut off long computations

        //iterative deepening puts the best move of x depth at the start of the search of the next level for a strong starting alpha
        for (int currentDepth = 1; currentDepth <= searchDepth; currentDepth++) {
        
        //best found move is moved to the front of the search from prior depths
        if (currentDepth > 1) {
            allMoves.remove(bestMove);
            allMoves.add(0, bestMove);
        }

        position[] currentBestMove = allMoves.get(0);
        int currentBestScore = Integer.MIN_VALUE;
        int alpha = Integer.MIN_VALUE;
        boolean timeUp = false;

        for (position[] move : allMoves) {
            //don't let search run too long
            if (currentDepth > 1 && (System.currentTimeMillis() - startTime) > timeLimitMs) {
                timeUp = true;
                break;
            }

            Piece captured = simulateMove(move[0], move[1]);
            int score = minimax(currentDepth - 1, alpha, Integer.MAX_VALUE, false, aiColor);
            undoSimulatedMove(move[0], move[1], captured);

            if (score > currentBestScore) {
                currentBestScore = score;
                currentBestMove = move;
            }
            //update alpha for faster pruning
            alpha = Math.max(alpha, currentBestScore);
        }

        //only update for fully checked move, time didnt run out
        if (!timeUp) {
            bestMove = currentBestMove;

            //stop for checkmate
            if (currentBestScore >= 90000) {
                break;
            }
        } else {
            break;
        }
    }

        boolean moved = makeMove(bestMove[0], bestMove[1]); //make the best move
        if (moved && isPromotionMove(bestMove[1])) {
            promotePawn(bestMove[1], "Queen"); //pawn promotion
        }
        return moved;
    }

    private int minimax(int depth, int alpha, int beta, boolean isMaximizing, piececolor aiColor) { //alpha beta pruning, search for best for ai/worst outcome for player
        piececolor currentTurnColor = isMaximizing //determine if searching for highest/lowest score
                ? aiColor
                : (aiColor == piececolor.WHITE ? piececolor.BLACK : piececolor.WHITE);

        if (depth == 0) { //get score for board at depth
            return evaluateBoard(aiColor);
        }
        
        List<position[]> moves = getAllLegalMoves(currentTurnColor); //find all the legal moves

        if (moves.isEmpty()) { //no moves left
            if (isCheck(currentTurnColor)) {
                return isMaximizing ? (-100000 - depth) : (100000 + depth); //get fastest or delay checkmate
            }
            return 0; //stalemate
        }

        sortMoves(moves);

        if (isMaximizing) { //looking for best score
            int maxEval = Integer.MIN_VALUE;
            for (position[] move : moves) { //for each move simulate the move
                Piece captured = simulateMove(move[0], move[1]);
                int eval = minimax(depth - 1, alpha, beta, false, aiColor);
                undoSimulatedMove(move[0], move[1], captured);

                maxEval = Math.max(maxEval, eval);
                alpha = Math.max(alpha, eval);
                if (beta <= alpha) break; //beta cutoff
            }
            return maxEval;
        } else { //worst score
            int minEval = Integer.MAX_VALUE;
            for (position[] move : moves) {
                Piece captured = simulateMove(move[0], move[1]);
                int eval = minimax(depth - 1, alpha, beta, true, aiColor);
                undoSimulatedMove(move[0], move[1], captured);

                minEval = Math.min(minEval, eval);
                beta = Math.min(beta, eval);
                if (beta <= alpha) break; //alpha cutoff
            }
            return minEval;
        }
    }

    private List<position[]> getAllLegalMoves(piececolor color) { //returns a list of all possible moves
        List<position[]> moves = new ArrayList<>();
        for (int r = 0; r < 8; r++) { //check every tile
            for (int c = 0; c < 8; c++) {
                Piece p = board.getPiece(r, c); //for each piece of the matching color, add every start -> end position possible to list
                if (p != null && p.getColor() == color) {
                    position start = new position(r, c);
                    for (position end : getLegalMovesForPieceAt(start)) {
                        moves.add(new position[]{start, end});
                    }
                }
            }
        }
        return moves;
    }

    private Piece simulateMove(position start, position end) { //try a move, check for captures
        Piece moving = board.getPiece(start.getRow(), start.getColumn());
        Piece captured = board.getPiece(end.getRow(), end.getColumn());
        board.setPiece(end.getRow(), end.getColumn(), moving);
        board.setPiece(start.getRow(), start.getColumn(), null);
        return captured;
    }

    private void undoSimulatedMove(position start, position end, Piece captured) { //undo temp
        Piece moving = board.getPiece(end.getRow(), end.getColumn());
        board.setPiece(start.getRow(), start.getColumn(), moving);
        board.setPiece(end.getRow(), end.getColumn(), captured);
    }

    private int evaluateBoard(piececolor aiColor) { //getting score for determining good moves
        int score = 0;
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                Piece p = board.getPiece(row, column);
                if (p == null) continue; //ignore empty spaces

                int value = getPieceValue(p) * 100; //determine piece's value

                int centerBonus = (4 - Math.abs(3 - row)) + (4 - Math.abs(3 - column)); //more points for being in the center
                if (p instanceof pawn) {
                    int advancement = (p.getColor() == piececolor.WHITE) ? (6 - row) : (row - 1); //more for pushing pawns closer to promotion
                    value += advancement * 10;
                } else if (!(p instanceof king)) {
                    value += centerBonus * 5;
                }

                if (p.getColor() == aiColor) { //value winning/losing position
                    score += value;
                } else {
                    score -= value;
                }
            }
        }
        return score;
    }

    public position getLastMoveStart() {
        return lastMoveStart;
    }

    public position getLastMoveEnd() {
        return lastMoveEnd;
    }

    private void sortMoves(List<position[]> moves) {
        moves.sort((a, b) -> {
            int scoreA = getMoveOrderScore(a);
            int scoreB = getMoveOrderScore(b);
            return Integer.compare(scoreB, scoreA); // Sort highest priority first
        });
    }

    private int getMoveOrderScore(position[] move) {
        Piece victim = board.getPiece(move[1].getRow(), move[1].getColumn());
        if (victim == null) {
            return 0; //normal move
        }
        Piece attacker = board.getPiece(move[0].getRow(), move[0].getColumn());
        return (10 * getPieceValue(victim)) - getPieceValue(attacker); //add prio to high value trades
    }

    private static class MoveState {
        final Piece[][] boardSnapshot = new Piece[8][8];
        final boolean[][] movedFlags = new boolean[8][8];
        final boolean[][] pawnEnPassFlags = new boolean[8][8];
        final boolean whiteTurn;
        final position enPassPosition;
        final int halfMoveClock;
        final position lastMoveStart;
        final position lastMoveEnd;
        final int whiteCapturedCount;
        final int blackCapturedCount;
        final int moveHistoryCount;
        String positionKeyToDecrement;

        MoveState(chessgame game) {
            for (int row = 0; row < 8; row++) {
                for (int column = 0; column < 8; column++) {
                    Piece p = game.board.getPiece(row, column);
                    boardSnapshot[row][column] = p;
                    if (p instanceof king king) movedFlags[row][column] = king.checkMoved();
                    if (p instanceof rook rook) movedFlags[row][column] = rook.checkMoved();
                    if (p instanceof pawn pawn) pawnEnPassFlags[row][column] = pawn.isEnPassant();
                }
            }

            this.whiteTurn = game.whiteTurn;
            this.enPassPosition = game.enPassPosition;
            this.halfMoveClock = game.halfMoveClock;
            this.lastMoveStart = game.lastMoveStart;
            this.lastMoveEnd = game.lastMoveEnd;
            this.whiteCapturedCount = game.whiteCapturedPieces.size();
            this.blackCapturedCount = game.blackCapturedPieces.size();
            this.moveHistoryCount = game.moveHistory.size();
            //this.positionKeyToDecrement = keyAdded;
        }
    }

    public boolean canUndo() { //check if theres even a move to undo
        return !undoStack.isEmpty();
    }

    public boolean undoLastMove() { //undo function
        if (undoStack.isEmpty()) return false; //wont work if no moves

        MoveState state = undoStack.pop(); //get the last snapshot from the top of the stack

        //set the piece/empty space from the snapshot to the board and set each flag
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                Piece p = state.boardSnapshot[row][column];
                board.setPiece(row, column, p);
                if (p instanceof king king) king.setMoved(state.movedFlags[row][column]);
                if (p instanceof rook rook) rook.setMoved(state.movedFlags[row][column]);
                if (p instanceof pawn pawn) pawn.setEnPassant(state.pawnEnPassFlags[row][column]);
            }
        }

        //set game variables/flags
        this.whiteTurn = state.whiteTurn;
        this.enPassPosition = state.enPassPosition;
        this.halfMoveClock = state.halfMoveClock;
        this.lastMoveStart = state.lastMoveStart;
        this.lastMoveEnd = state.lastMoveEnd;
        this.selectedPosition = null;

        //trim the captured lists
        while (whiteCapturedPieces.size() > state.whiteCapturedCount) {
            whiteCapturedPieces.remove(whiteCapturedPieces.size() - 1);
        }
        while (blackCapturedPieces.size() > state.blackCapturedCount) {
            blackCapturedPieces.remove(blackCapturedPieces.size() - 1);
        }
        while (moveHistory.size() > state.moveHistoryCount) {
            moveHistory.remove(moveHistory.size() - 1);
        }

        //reset 3 rep rule
        if (state.positionKeyToDecrement != null) {
            int count = positionHistory.getOrDefault(state.positionKeyToDecrement, 0);
            if (count <= 1) {
                positionHistory.remove(state.positionKeyToDecrement);
            } else {
                positionHistory.put(state.positionKeyToDecrement, count - 1);
            }
        }

        return true;
    }


}

