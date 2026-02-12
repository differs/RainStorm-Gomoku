"""Chess engine wrapper using python-chess library."""

import chess
import random
from typing import Optional, List, Tuple
from dataclasses import dataclass
from enum import Enum, auto


@dataclass
class ChessMove:
    """Represents a chess move with additional metadata."""

    san: str  # Standard Algebraic Notation
    uci: str  # UCI notation
    from_square: int
    to_square: int
    promotion: Optional[str] = None
    is_capture: bool = False
    is_check: bool = False
    is_checkmate: bool = False

    def __repr__(self) -> str:
        return f"ChessMove({self.san})"


class MoveQuality(Enum):
    """Quality classification for a move."""

    EXCELLENT = auto()
    GOOD = auto()
    ACCEPTABLE = auto()
    QUESTIONABLE = auto()
    BAD = auto()
    MISTAKE = auto()
    BLUNDER = auto()


class ChessEngine:
    """Simple chess engine wrapper with move generation and evaluation."""

    def __init__(self, board: Optional[chess.Board] = None):
        self.board = board or chess.Board()

    def reset(self) -> None:
        """Reset board to starting position."""
        self.board = chess.Board()

    def get_fen(self) -> str:
        """Get current board position as FEN string."""
        return self.board.fen()

    def set_fen(self, fen: str) -> bool:
        """Set board position from FEN string."""
        try:
            self.board = chess.Board(fen)
            return True
        except ValueError:
            return False

    def get_legal_moves(self) -> List[ChessMove]:
        """Get all legal moves from current position."""
        moves = []
        for move in self.board.legal_moves:
            san = self.board.san(move)
            is_capture = self.board.is_capture(move)
            is_check = self.board.gives_check(move)
            is_checkmate = self.board.is_checkmate()

            promotion = None
            if move.promotion:
                promotion = chess.PIECE_SYMBOLS[move.promotion - 1]

            moves.append(
                ChessMove(
                    san=san,
                    uci=move.uci(),
                    from_square=move.from_square,
                    to_square=move.to_square,
                    promotion=promotion,
                    is_capture=is_capture,
                    is_check=is_check,
                    is_checkmate=is_checkmate,
                )
            )
        return moves

    def make_move(self, uci_move: str) -> bool:
        """Make a move using UCI notation."""
        try:
            move = chess.Move.from_uci(uci_move)
            if move in self.board.legal_moves:
                self.board.push(move)
                return True
            return False
        except ValueError:
            return False

    def make_move_san(self, san: str) -> bool:
        """Make a move using SAN notation."""
        try:
            move = self.board.parse_san(san)
            if move in self.board.legal_moves:
                self.board.push(move)
                return True
            return False
        except ValueError:
            return False

    def undo_move(self) -> Optional[str]:
        """Undo last move and return UCI notation."""
        if len(self.board.move_stack) > 0:
            move = self.board.pop()
            return move.uci()
        return None

    def is_checkmate(self) -> bool:
        """Check if current position is checkmate."""
        return self.board.is_checkmate()

    def is_stalemate(self) -> bool:
        """Check if current position is stalemate."""
        return self.board.is_stalemate()

    def is_game_over(self) -> bool:
        """Check if game is over."""
        return self.board.is_game_over()

    def get_game_result(self) -> Optional[str]:
        """Get game result as string."""
        if self.board.is_checkmate():
            return "checkmate"
        elif self.board.is_stalemate():
            return "stalemate"
        elif self.board.is_insufficient_material():
            return "insufficient_material"
        elif self.board.is_fifty_moves():
            return "fifty_moves"
        elif self.board.is_repetition():
            return "repetition"
        return None

    def get_turn(self) -> str:
        """Get current player to move."""
        return "white" if self.board.turn == chess.WHITE else "black"

    def get_piece_at(self, square: int) -> Optional[str]:
        """Get piece symbol at square."""
        piece = self.board.piece_at(square)
        if piece:
            color = "w" if piece.color == chess.WHITE else "b"
            symbol = chess.PIECE_SYMBOLS[piece.piece_type]
            return color + symbol
        return None

    def get_board_string(self) -> str:
        """Get ASCII representation of board."""
        return str(self.board)

    def count_material(self, color: chess.Color) -> float:
        """Count material value for a color."""
        values = {
            chess.PAWN: 1,
            chess.KNIGHT: 3,
            chess.BISHOP: 3,
            chess.ROOK: 5,
            chess.QUEEN: 9,
        }
        total = 0
        for square in chess.SQUARES:
            piece = self.board.piece_at(square)
            if piece and piece.color == color:
                total += values.get(piece.piece_type, 0)
        return total

    def get_material_difference(self) -> Tuple[float, float]:
        """Get material difference (white, black)."""
        white_material = self.count_material(chess.WHITE)
        black_material = self.count_material(chess.BLACK)
        return white_material, black_material

    def get_development_score(self) -> float:
        """Simple development score (higher = better development)."""
        score = 0
        for square in chess.SQUARES:
            piece = self.board.piece_at(square)
            if piece:
                if piece.piece_type == chess.PAWN:
                    if piece.color == chess.WHITE:
                        score += 0.1 * (7 - chess.square_rank(square))
                    else:
                        score -= 0.1 * chess.square_rank(square)
                elif piece.piece_type in (chess.KNIGHT, chess.BISHOP):
                    if piece.color == chess.WHITE:
                        if chess.square_rank(square) > 1:
                            score += 0.5
                    else:
                        if chess.square_rank(square) < 6:
                            score -= 0.5
        return score

    def get_control_of_center(self) -> float:
        """Simple center control score."""
        center_squares = [chess.E4, chess.D4, chess.E5, chess.D5]
        score = 0
        for square in center_squares:
            attackers = self.board.attackers(chess.WHITE, square)
            opponent_attackers = self.board.attackers(chess.BLACK, square)
            score += len(attackers) * 0.1
            score -= len(opponent_attackers) * 0.1
        return score

    def evaluate_position(self) -> float:
        """Simple position evaluation."""
        white_material, black_material = self.get_material_difference()
        material_score = white_material - black_material
        development_score = self.get_development_score()
        center_score = self.get_control_of_center()

        total = material_score + development_score + center_score
        return total

    def get_best_move(
        self,
        color: str = "white",
        timeout_ms: int = 3000,
        max_depth: int = 3,
    ) -> Optional[ChessMove]:
        """Get best move using simple evaluation (placeholder for stronger AI)."""
        moves = self.get_legal_moves()

        if not moves:
            return None

        original_turn = self.board.turn
        self.board.turn = chess.WHITE if color == "white" else chess.BLACK

        best_move = None
        best_score = float("-inf") if color == "white" else float("inf")

        for move in moves:
            self.board.push(move)
            score = self.evaluate_position()
            self.board.pop()

            if color == "white" and score > best_score:
                best_score = score
                best_move = move
            elif color == "black" and score < best_score:
                best_score = score
                best_move = move

        self.board.turn = original_turn

        if best_move:
            san = self.board.san(best_move)
            return ChessMove(
                san=san,
                uci=best_move.uci(),
                from_square=best_move.from_square,
                to_square=best_move.to_square,
                promotion=chess.PIECE_SYMBOLS[best_move.promotion - 1]
                if best_move.promotion
                else None,
                is_capture=self.board.is_capture(best_move),
                is_check=self.board.gives_check(best_move),
                is_checkmate=self.board.is_checkmate(),
            )

        return None

    def get_random_move(self) -> Optional[ChessMove]:
        """Get a random legal move."""
        moves = self.get_legal_moves()
        if moves:
            move = random.choice(moves)
            return move
        return None

    def get_opening_move(self) -> Optional[ChessMove]:
        """Get a common opening move."""
        opening_moves = {
            "e4": ["e4", "d4", "Nf3", "c4"],
            "d4": ["d4", "Nf3", "c4", "e4"],
            "Nf3": ["Nf3", "g3", "b3"],
            "c4": ["c4", "Nf3"],
            "f4": ["f4", "Nf3"],
            "b4": ["b4", "Nf3"],
        }

        current_fen = self.board.fen()
        if current_fen == chess.Board().fen():
            move_san = random.choice(["e4", "d4", "Nf3", "c4"])
            if self.make_move_san(move_san):
                self.undo_move()
                return self.get_move_by_san(move_san)

        return self.get_random_move()

    def get_move_by_san(self, san: str) -> Optional[ChessMove]:
        """Get move object by SAN notation."""
        try:
            move = self.board.parse_san(san)
            if move in self.board.legal_moves:
                return ChessMove(
                    san=san,
                    uci=move.uci(),
                    from_square=move.from_square,
                    to_square=move.to_square,
                    promotion=chess.PIECE_SYMBOLS[move.promotion]
                    if move.promotion
                    else None,
                    is_capture=self.board.is_capture(move),
                    is_check=self.board.gives_check(move),
                    is_checkmate=self.board.is_checkmate(),
                )
        except ValueError:
            pass
        return None

    def __repr__(self) -> str:
        return f"ChessEngine({self.board.fen()[:30]}...)"
