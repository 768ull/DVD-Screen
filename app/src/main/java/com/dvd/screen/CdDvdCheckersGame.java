package com.dvd.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/**
 * Local two-player 8x8 draughts game. The pieces are rendered as the actual
 * CD 💿 and DVD 📀 emoji glyphs; Android Canvas draws the entire interface.
 */
final class CdDvdCheckersGame {
    static final int ACTION_NONE = 0;
    static final int ACTION_BACK = 1;

    private static final int EMPTY = 0;
    private static final int CD_MAN = 1;
    private static final int DVD_MAN = 2;
    private static final int CD_KING = 3;
    private static final int DVD_KING = 4;

    private static final int CD_PLAYER = 1;
    private static final int DVD_PLAYER = 2;

    private static final int[][] DIAGONALS = {
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1}
    };

    private final Context context;
    private final int[][] board = new int[8][8];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF boardBounds = new RectF();
    private final RectF backBounds = new RectF();
    private final RectF restartBounds = new RectF();
    private final RectF twoPlayerModeBounds = new RectF();
    private final RectF machineModeBounds = new RectF();

    private float density = 1f;
    private float viewWidth;
    private float viewHeight;
    private float boardSize;
    private float cellSize;
    private float boardLeft;
    private float boardTop;

    private int currentPlayer = CD_PLAYER;
    private int selectedRow = -1;
    private int selectedColumn = -1;
    private int winner;
    private boolean forcedCaptureChain;
    private boolean gameOver;
    private boolean modeChosen;
    private boolean versusMachine;

    private final ArrayList<Move> selectedMoves = new ArrayList<>();

    CdDvdCheckersGame(Context context) {
        this.context = context.getApplicationContext();
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    void start(int width, int height, float screenDensity) {
        density = Math.max(0.75f, screenDensity);
        viewWidth = Math.max(1f, width);
        viewHeight = Math.max(1f, height);

        // Leave room for the header and the one-line instruction below the board.
        boardSize = Math.min(dp(520f),
                Math.min(viewWidth - dp(20f), viewHeight - dp(90f)));
        boardSize = Math.max(dp(72f), boardSize);
        cellSize = boardSize / 8f;
        boardLeft = (viewWidth - boardSize) * 0.5f;
        boardTop = Math.max(dp(43f), (viewHeight - boardSize) * 0.5f);
        boardTop = Math.min(boardTop, Math.max(dp(42f), viewHeight - boardSize - dp(38f)));
        boardBounds.set(boardLeft, boardTop,
                boardLeft + boardSize, boardTop + boardSize);

        backBounds.set(dp(9f), dp(8f), dp(67f), dp(37f));
        restartBounds.set(viewWidth - dp(78f), dp(8f),
                viewWidth - dp(9f), dp(37f));

        float modeWidth = Math.min(dp(250f), viewWidth - dp(32f));
        float modeHeight = dp(44f);
        float modeCenterY = viewHeight * 0.5f;
        twoPlayerModeBounds.set(
                (viewWidth - modeWidth) * 0.5f,
                modeCenterY - modeHeight - dp(7f),
                (viewWidth + modeWidth) * 0.5f,
                modeCenterY - dp(7f));
        machineModeBounds.set(
                (viewWidth - modeWidth) * 0.5f,
                modeCenterY + dp(7f),
                (viewWidth + modeWidth) * 0.5f,
                modeCenterY + modeHeight + dp(7f));

        modeChosen = false;
        versusMachine = false;
        resetBoard();
    }

    int handleTap(float x, float y) {
        if (backBounds.contains(x, y)) {
            return ACTION_BACK;
        }
        if (!modeChosen) {
            if (twoPlayerModeBounds.contains(x, y)) {
                versusMachine = false;
                modeChosen = true;
                resetBoard();
            } else if (machineModeBounds.contains(x, y)) {
                versusMachine = true;
                modeChosen = true;
                resetBoard();
            }
            return ACTION_NONE;
        }
        if (restartBounds.contains(x, y)) {
            resetBoard();
            return ACTION_NONE;
        }
        if (gameOver || (versusMachine && currentPlayer == DVD_PLAYER)
                || !boardBounds.contains(x, y)) {
            return ACTION_NONE;
        }

        int column = (int) ((x - boardLeft) / cellSize);
        int row = (int) ((y - boardTop) / cellSize);
        if (row < 0 || row >= 8 || column < 0 || column >= 8) {
            return ACTION_NONE;
        }
        handleSquareTap(row, column);
        return ACTION_NONE;
    }

    private void resetBoard() {
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                board[row][column] = EMPTY;
                if (((row + column) & 1) == 1) {
                    if (row < 3) {
                        board[row][column] = DVD_MAN;
                    } else if (row > 4) {
                        board[row][column] = CD_MAN;
                    }
                }
            }
        }

        currentPlayer = CD_PLAYER;
        selectedRow = -1;
        selectedColumn = -1;
        selectedMoves.clear();
        winner = 0;
        forcedCaptureChain = false;
        gameOver = false;
    }

    private void handleSquareTap(int row, int column) {
        if (selectedRow >= 0) {
            for (Move move : selectedMoves) {
                if (move.toRow == row && move.toColumn == column) {
                    applyMove(move);
                    return;
                }
            }
        }

        int piece = board[row][column];
        if (ownerOf(piece) == currentPlayer
                && (!forcedCaptureChain
                || (row == selectedRow && column == selectedColumn))) {
            selectPiece(row, column);
            return;
        }

        if (!forcedCaptureChain) {
            clearSelection();
        }
    }

    private void selectPiece(int row, int column) {
        boolean captureRequired = hasAnyCapture(currentPlayer);
        ArrayList<Move> moves = getMovesForPiece(row, column, captureRequired);
        if (moves.isEmpty()) {
            if (!forcedCaptureChain) {
                clearSelection();
            }
            return;
        }
        selectedRow = row;
        selectedColumn = column;
        selectedMoves.clear();
        selectedMoves.addAll(moves);
    }

    private void applyMove(Move move) {
        int piece = board[move.fromRow][move.fromColumn];
        board[move.fromRow][move.fromColumn] = EMPTY;
        board[move.toRow][move.toColumn] = piece;

        if (move.capturedRow >= 0) {
            board[move.capturedRow][move.capturedColumn] = EMPTY;
        }

        // Promotion immediately changes the man into a king. The emoji remains
        // visible and a small crown marks the crowned piece.
        if (piece == CD_MAN && move.toRow == 0) {
            board[move.toRow][move.toColumn] = CD_KING;
        } else if (piece == DVD_MAN && move.toRow == 7) {
            board[move.toRow][move.toColumn] = DVD_KING;
        }

        if (move.capturedRow >= 0) {
            ArrayList<Move> followUps = getMovesForPiece(
                    move.toRow, move.toColumn, true);
            if (!followUps.isEmpty()) {
                selectedRow = move.toRow;
                selectedColumn = move.toColumn;
                selectedMoves.clear();
                selectedMoves.addAll(followUps);
                forcedCaptureChain = true;
                return;
            }
        }

        finishTurn();
    }

    private void finishTurn() {
        clearSelection();
        forcedCaptureChain = false;
        currentPlayer = currentPlayer == CD_PLAYER ? DVD_PLAYER : CD_PLAYER;

        if (countPieces(currentPlayer) == 0 || !hasAnyMove(currentPlayer)) {
            winner = currentPlayer == CD_PLAYER ? DVD_PLAYER : CD_PLAYER;
            gameOver = true;
            return;
        }

        // In machine mode the DVD side is controlled by the built-in CPU.
        // It completes the whole turn, including forced multiple captures.
        if (versusMachine && currentPlayer == DVD_PLAYER) {
            runComputerTurn();
        }
    }

    private void runComputerTurn() {
        int safety = 0;
        while (!gameOver && currentPlayer == DVD_PLAYER && safety++ < 24) {
            ArrayList<Move> legalMoves = getAllLegalMoves(DVD_PLAYER);
            if (legalMoves.isEmpty()) {
                winner = CD_PLAYER;
                gameOver = true;
                return;
            }

            Move move = chooseComputerMove(legalMoves);
            int movingRow = move.toRow;
            int movingColumn = move.toColumn;
            boolean captured = move.capturedRow >= 0;
            applyMoveToBoard(move);

            int chainSafety = 0;
            while (captured && chainSafety++ < 12) {
                ArrayList<Move> followUps = getMovesForPiece(
                        movingRow, movingColumn, true);
                if (followUps.isEmpty()) {
                    break;
                }
                Move next = chooseComputerMove(followUps);
                movingRow = next.toRow;
                movingColumn = next.toColumn;
                applyMoveToBoard(next);
                captured = next.capturedRow >= 0;
            }

            clearSelection();
            forcedCaptureChain = false;
            currentPlayer = CD_PLAYER;
            if (countPieces(CD_PLAYER) == 0 || !hasAnyMove(CD_PLAYER)) {
                winner = DVD_PLAYER;
                gameOver = true;
            }
        }
    }

    private ArrayList<Move> getAllLegalMoves(int player) {
        ArrayList<Move> moves = new ArrayList<>();
        boolean capturesOnly = hasAnyCapture(player);
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                if (ownerOf(board[row][column]) == player) {
                    moves.addAll(getMovesForPiece(row, column, capturesOnly));
                }
            }
        }
        return moves;
    }

    private Move chooseComputerMove(List<Move> moves) {
        Move bestMove = moves.get(0);
        int bestScore = Integer.MIN_VALUE;
        for (Move move : moves) {
            int piece = board[move.fromRow][move.fromColumn];
            int score = 0;

            if (move.capturedRow >= 0) {
                int capturedPiece = board[move.capturedRow][move.capturedColumn];
                score += isKing(capturedPiece) ? 260 : 220;
            }
            if (piece == DVD_MAN && move.toRow == 7) {
                score += 180;
            } else if (piece == DVD_MAN) {
                score += move.toRow * 5;
            }
            if (isKing(piece)) {
                score += 18;
            }

            int centerDistance = Math.abs(3 - move.toColumn)
                    + Math.abs(3 - move.toRow);
            score += 12 - centerDistance * 2;
            score += (move.toRow * 3 + move.toColumn * 5
                    + move.fromRow + move.fromColumn) % 7;

            if (score > bestScore) {
                bestScore = score;
                bestMove = move;
            }
        }
        return bestMove;
    }

    private void applyMoveToBoard(Move move) {
        int piece = board[move.fromRow][move.fromColumn];
        board[move.fromRow][move.fromColumn] = EMPTY;
        board[move.toRow][move.toColumn] = piece;
        if (move.capturedRow >= 0) {
            board[move.capturedRow][move.capturedColumn] = EMPTY;
        }
        if (piece == CD_MAN && move.toRow == 0) {
            board[move.toRow][move.toColumn] = CD_KING;
        } else if (piece == DVD_MAN && move.toRow == 7) {
            board[move.toRow][move.toColumn] = DVD_KING;
        }
    }

    private void clearSelection() {
        selectedRow = -1;
        selectedColumn = -1;
        selectedMoves.clear();
    }

    private int countPieces(int player) {
        int count = 0;
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                if (ownerOf(board[row][column]) == player) {
                    count++;
                }
            }
        }
        return count;
    }

    private boolean hasAnyCapture(int player) {
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                if (ownerOf(board[row][column]) != player) {
                    continue;
                }
                if (!getMovesForPiece(row, column, true).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasAnyMove(int player) {
        boolean captureRequired = hasAnyCapture(player);
        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                if (ownerOf(board[row][column]) == player
                        && !getMovesForPiece(row, column, captureRequired).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }

    private ArrayList<Move> getMovesForPiece(int row, int column,
                                             boolean capturesOnly) {
        ArrayList<Move> moves = new ArrayList<>();
        int piece = board[row][column];
        int owner = ownerOf(piece);
        if (owner == 0) {
            return moves;
        }

        boolean king = isKing(piece);
        int forward = owner == CD_PLAYER ? -1 : 1;

        for (int[] direction : DIAGONALS) {
            int dr = direction[0];
            int dc = direction[1];
            int nextRow = row + dr;
            int nextColumn = column + dc;

            if (!king) {
                // Brazilian-style men move forward, but may capture in any
                // diagonal direction. Captures are compulsory for the side.
                if (!capturesOnly && dr == forward
                        && isInside(nextRow, nextColumn)
                        && board[nextRow][nextColumn] == EMPTY) {
                    moves.add(new Move(row, column, nextRow, nextColumn, -1, -1));
                }

                if (isInside(nextRow, nextColumn)
                        && ownerOf(board[nextRow][nextColumn]) == opponent(owner)) {
                    int landingRow = row + dr * 2;
                    int landingColumn = column + dc * 2;
                    if (isInside(landingRow, landingColumn)
                            && board[landingRow][landingColumn] == EMPTY) {
                        moves.add(new Move(row, column, landingRow, landingColumn,
                                nextRow, nextColumn));
                    }
                }
                continue;
            }

            // Dama (king) slides any number of empty diagonal squares. For a
            // capture, the first opposing piece on a diagonal may be jumped
            // and any empty square beyond it is a legal landing square.
            boolean enemySeen = false;
            int enemyRow = -1;
            int enemyColumn = -1;
            int scanRow = nextRow;
            int scanColumn = nextColumn;
            while (isInside(scanRow, scanColumn)) {
                int occupant = board[scanRow][scanColumn];
                if (occupant == EMPTY) {
                    if (!capturesOnly && !enemySeen) {
                        moves.add(new Move(row, column, scanRow, scanColumn, -1, -1));
                    } else if (enemySeen) {
                        moves.add(new Move(row, column, scanRow, scanColumn,
                                enemyRow, enemyColumn));
                    }
                } else {
                    if (enemySeen || ownerOf(occupant) == owner) {
                        break;
                    }
                    enemySeen = true;
                    enemyRow = scanRow;
                    enemyColumn = scanColumn;
                }
                scanRow += dr;
                scanColumn += dc;
            }
        }
        return moves;
    }

    private static boolean isInside(int row, int column) {
        return row >= 0 && row < 8 && column >= 0 && column < 8;
    }

    private static int ownerOf(int piece) {
        if (piece == CD_MAN || piece == CD_KING) {
            return CD_PLAYER;
        }
        if (piece == DVD_MAN || piece == DVD_KING) {
            return DVD_PLAYER;
        }
        return 0;
    }

    private static int opponent(int player) {
        return player == CD_PLAYER ? DVD_PLAYER : CD_PLAYER;
    }

    private static boolean isKing(int piece) {
        return piece == CD_KING || piece == DVD_KING;
    }

    void draw(Canvas canvas, int width, int height, float screenDensity) {
        if (viewWidth != width || viewHeight != height
                || Math.abs(density - screenDensity) > 0.01f) {
            boolean hadMode = modeChosen;
            boolean wasCpu = versusMachine;
            start(width, height, screenDensity);
            if (hadMode) {
                modeChosen = true;
                versusMachine = wasCpu;
                resetBoard();
            }
        }

        canvas.drawColor(Color.rgb(5, 10, 18));
        if (!modeChosen) {
            drawModeSelection(canvas);
            return;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(220, 10, 19, 31));
        canvas.drawRoundRect(dp(7f), dp(6f), viewWidth - dp(7f),
                dp(40f), dp(9f), dp(9f), paint);

        paint.setColor(Color.rgb(27, 45, 64));
        canvas.drawRoundRect(backBounds, dp(7f), dp(7f), paint);
        paint.setColor(Color.rgb(34, 88, 132));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(0.8f));
        canvas.drawRoundRect(backBounds, dp(7f), dp(7f), paint);
        paint.setStyle(Paint.Style.FILL);

        textPaint.setColor(Color.WHITE);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(dp(10f));
        canvas.drawText("‹ MENU", backBounds.centerX(),
                backBounds.centerY() + dp(3.5f), textPaint);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(dp(11f));
        canvas.drawText(versusMachine ? "DAMA • CONTRA MÁQUINA" : "DAMA • P1 vs P2",
                viewWidth * 0.5f, dp(22f), textPaint);

        paint.setColor(Color.rgb(27, 45, 64));
        canvas.drawRoundRect(restartBounds, dp(7f), dp(7f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.rgb(34, 88, 132));
        canvas.drawRoundRect(restartBounds, dp(7f), dp(7f), paint);
        paint.setStyle(Paint.Style.FILL);
        textPaint.setTextSize(dp(9f));
        canvas.drawText("NOVA", restartBounds.centerX(),
                restartBounds.centerY() + dp(3f), textPaint);

        drawBoard(canvas);
        drawPieces(canvas);
        drawFooter(canvas);

        if (gameOver) {
            drawWinnerOverlay(canvas);
        }
    }

    private void drawModeSelection(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.argb(225, 12, 23, 37));
        float cardWidth = Math.min(viewWidth - dp(24f), dp(420f));
        float cardHeight = Math.min(viewHeight - dp(24f), dp(240f));
        RectF card = new RectF(
                (viewWidth - cardWidth) * 0.5f,
                (viewHeight - cardHeight) * 0.5f,
                (viewWidth + cardWidth) * 0.5f,
                (viewHeight + cardHeight) * 0.5f);
        canvas.drawRoundRect(card, dp(14f), dp(14f), paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.2f));
        paint.setColor(Color.rgb(53, 105, 151));
        canvas.drawRoundRect(card, dp(14f), dp(14f), paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setColor(Color.rgb(27, 45, 64));
        canvas.drawRoundRect(backBounds, dp(7f), dp(7f), paint);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(dp(9f));
        textPaint.setColor(Color.WHITE);
        canvas.drawText("‹ MENU", backBounds.centerX(),
                backBounds.centerY() + dp(3f), textPaint);

        textPaint.setTextSize(dp(18f));
        canvas.drawText("JOGO DE DAMA", card.centerX(),
                card.top + dp(34f), textPaint);
        textPaint.setTextSize(dp(9f));
        textPaint.setColor(Color.rgb(174, 196, 218));
        canvas.drawText("Escolha como deseja jogar",
                card.centerX(), card.top + dp(52f), textPaint);

        drawModeButton(canvas, twoPlayerModeBounds,
                "P1 💿  vs  P2 📀", "Dois jogadores no mesmo aparelho");
        drawModeButton(canvas, machineModeBounds,
                "P1 💿  vs  MÁQUINA", "Enfrente o computador");
    }

    private void drawModeButton(Canvas canvas, RectF bounds,
                                String title, String subtitle) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(25, 54, 79));
        canvas.drawRoundRect(bounds, dp(9f), dp(9f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1f));
        paint.setColor(Color.rgb(61, 132, 190));
        canvas.drawRoundRect(bounds, dp(9f), dp(9f), paint);
        paint.setStyle(Paint.Style.FILL);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(dp(11f));
        textPaint.setColor(Color.WHITE);
        canvas.drawText(title, bounds.centerX(),
                bounds.centerY() - dp(2f), textPaint);
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        textPaint.setTextSize(dp(7.5f));
        textPaint.setColor(Color.rgb(174, 201, 225));
        canvas.drawText(subtitle, bounds.centerX(),
                bounds.centerY() + dp(12f), textPaint);
    }

    private void drawBoard(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(85, 110, 133));
        canvas.drawRoundRect(boardBounds, dp(5f), dp(5f), paint);

        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                float left = boardLeft + column * cellSize;
                float top = boardTop + row * cellSize;
                RectF square = new RectF(left, top,
                        left + cellSize, top + cellSize);

                boolean playable = ((row + column) & 1) == 1;
                paint.setColor(playable
                        ? Color.rgb(30, 48, 67) : Color.rgb(194, 204, 211));
                canvas.drawRect(square, paint);

                if (row == selectedRow && column == selectedColumn) {
                    paint.setColor(Color.argb(125, 35, 145, 255));
                    canvas.drawRect(square, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(2f));
                    paint.setColor(Color.rgb(83, 181, 255));
                    canvas.drawRect(square, paint);
                    paint.setStyle(Paint.Style.FILL);
                }
            }
        }

        // Legal destinations are shown as subtle blue markers.
        for (Move move : selectedMoves) {
            float cx = boardLeft + (move.toColumn + 0.5f) * cellSize;
            float cy = boardTop + (move.toRow + 0.5f) * cellSize;
            paint.setColor(Color.argb(190, 74, 174, 255));
            canvas.drawCircle(cx, cy, cellSize * 0.12f, paint);
            if (move.capturedRow >= 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1.5f));
                paint.setColor(Color.argb(220, 255, 213, 104));
                canvas.drawCircle(cx, cy, cellSize * 0.22f, paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
    }

    private void drawPieces(Canvas canvas) {
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));

        for (int row = 0; row < 8; row++) {
            for (int column = 0; column < 8; column++) {
                int piece = board[row][column];
                if (piece == EMPTY) {
                    continue;
                }
                float cx = boardLeft + (column + 0.5f) * cellSize;
                float cy = boardTop + (row + 0.5f) * cellSize;

                textPaint.setTextSize(cellSize * 0.70f);
                textPaint.setColor(Color.WHITE);
                String emoji = ownerOf(piece) == CD_PLAYER ? "💿" : "📀";
                Paint.FontMetrics metrics = textPaint.getFontMetrics();
                float baseline = cy - (metrics.ascent + metrics.descent) * 0.5f;
                canvas.drawText(emoji, cx, baseline, textPaint);

                if (isKing(piece)) {
                    textPaint.setTextSize(cellSize * 0.25f);
                    textPaint.setColor(Color.rgb(255, 216, 102));
                    canvas.drawText("👑", cx + cellSize * 0.27f,
                            cy - cellSize * 0.24f, textPaint);
                }
            }
        }
    }

    private void drawFooter(Canvas canvas) {
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(dp(9f));

        if (gameOver) {
            textPaint.setColor(Color.rgb(255, 222, 132));
            canvas.drawText("PARTIDA ENCERRADA", viewWidth * 0.5f,
                    Math.min(viewHeight - dp(8f), boardBounds.bottom + dp(18f)),
                    textPaint);
            return;
        }

        textPaint.setColor(Color.WHITE);
        String turn;
        if (currentPlayer == CD_PLAYER) {
            turn = "VEZ DO P1 • CD 💿";
        } else {
            turn = versusMachine ? "VEZ DA MÁQUINA • DVD 📀" : "VEZ DO P2 • DVD 📀";
        }
        canvas.drawText(turn, viewWidth * 0.5f,
                boardBounds.bottom + dp(15f), textPaint);

        textPaint.setTextSize(dp(7.5f));
        textPaint.setColor(Color.rgb(171, 193, 215));
        String instruction = forcedCaptureChain
                ? "Continue a captura com a mesma peça"
                : (hasAnyCapture(currentPlayer)
                ? "Captura obrigatória" : "Toque na peça e depois na casa de destino");
        canvas.drawText(instruction, viewWidth * 0.5f,
                Math.min(viewHeight - dp(5f), boardBounds.bottom + dp(28f)),
                textPaint);
    }

    private void drawWinnerOverlay(Canvas canvas) {
        paint.setColor(Color.argb(180, 0, 0, 0));
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, paint);

        float cardWidth = Math.min(viewWidth - dp(28f), dp(270f));
        float cardHeight = dp(112f);
        RectF card = new RectF(
                (viewWidth - cardWidth) * 0.5f,
                (viewHeight - cardHeight) * 0.5f,
                (viewWidth + cardWidth) * 0.5f,
                (viewHeight + cardHeight) * 0.5f
        );

        paint.setColor(Color.rgb(14, 25, 39));
        canvas.drawRoundRect(card, dp(12f), dp(12f), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.2f));
        paint.setColor(Color.rgb(57, 119, 174));
        canvas.drawRoundRect(card, dp(12f), dp(12f), paint);
        paint.setStyle(Paint.Style.FILL);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textPaint.setTextSize(dp(15f));
        textPaint.setColor(Color.WHITE);
        String winText;
        if (winner == CD_PLAYER) {
            winText = versusMachine ? "P1 💿 VENCEU!" : "P1 • CD 💿 VENCEU!";
        } else {
            winText = versusMachine ? "MÁQUINA 📀 VENCEU!" : "P2 • DVD 📀 VENCEU!";
        }
        canvas.drawText(winText, card.centerX(), card.top + dp(36f), textPaint);
        textPaint.setTextSize(dp(9f));
        textPaint.setColor(Color.rgb(188, 207, 226));
        canvas.drawText("Toque em NOVA para jogar outra vez",
                card.centerX(), card.top + dp(62f), textPaint);
    }

    private float dp(float value) {
        return value * density;
    }

    private static int ownerOfSafe(int piece) {
        return ownerOf(piece);
    }

    private static final class Move {
        final int fromRow;
        final int fromColumn;
        final int toRow;
        final int toColumn;
        final int capturedRow;
        final int capturedColumn;

        Move(int fromRow, int fromColumn, int toRow, int toColumn,
             int capturedRow, int capturedColumn) {
            this.fromRow = fromRow;
            this.fromColumn = fromColumn;
            this.toRow = toRow;
            this.toColumn = toColumn;
            this.capturedRow = capturedRow;
            this.capturedColumn = capturedColumn;
        }
    }
}
