use std::os::raw::c_int;
use std::panic::catch_unwind;
use std::ptr;

#[repr(C)]
#[derive(Copy, Clone)]
pub struct MoveResult {
    x: c_int,
    y: c_int,
    score: c_int,
    error: c_int,
}

#[repr(C)]
#[derive(Copy, Clone)]
pub enum GameResultC {
    Continue = 0,
    BlackWins = 1,
    WhiteWins = 2,
    Draw = 3,
}

pub struct AIContainer {
    ai: super::AI,
}

#[no_mangle]
pub extern "C" fn gomoku_ai_init() {}

#[no_mangle]
pub extern "C" fn gomoku_ai_new() -> *mut AIContainer {
    let result = catch_unwind(|| {
        let ai = super::AI::new();
        Box::into_raw(Box::new(AIContainer { ai }))
    });
    match result {
        Ok(ptr) => ptr,
        Err(_) => ptr::null_mut(),
    }
}

#[no_mangle]
pub extern "C" fn gomoku_ai_free(ptr: *mut AIContainer) {
    if !ptr.is_null() {
        let _ = catch_unwind(|| unsafe {
            let _ = Box::from_raw(ptr);
        });
    }
}

#[no_mangle]
pub extern "C" fn gomoku_ai_best_move(
    ptr: *mut AIContainer,
    moves_x: *const c_int,
    moves_y: *const c_int,
    moves_count: c_int,
    _renju: c_int,
) -> *mut MoveResult {
    let result = catch_unwind(|| {
        if ptr.is_null() {
            return Box::into_raw(Box::new(MoveResult {
                x: -1,
                y: -1,
                score: 0,
                error: 1,
            }));
        }

        if moves_count > 0 && (moves_x.is_null() || moves_y.is_null()) {
            return Box::into_raw(Box::new(MoveResult {
                x: -1,
                y: -1,
                score: 0,
                error: 1,
            }));
        }

        let container = unsafe { &mut *ptr };

        container.ai.reset();

        let player = if moves_count % 2 == 0 {
            super::Player::Black
        } else {
            super::Player::White
        };

        for i in 0..moves_count as usize {
            let row = unsafe { *moves_x.offset(i as isize) } as usize;
            let col = unsafe { *moves_y.offset(i as isize) } as usize;
            let move_player = if i % 2 == 0 {
                super::Player::Black
            } else {
                super::Player::White
            };
            container.ai.make_move(row, col, move_player);
        }

        let (row, col) = container.ai.best_move(player);

        Box::into_raw(Box::new(MoveResult {
            x: row as c_int,
            y: col as c_int,
            score: 0,
            error: 0,
        }))
    });

    match result {
        Ok(ptr) => ptr,
        Err(_) => Box::into_raw(Box::new(MoveResult {
            x: -1,
            y: -1,
            score: 0,
            error: 1,
        })),
    }
}

#[no_mangle]
pub extern "C" fn gomoku_ai_check_draw(ptr: *mut AIContainer) -> GameResultC {
    if ptr.is_null() {
        return GameResultC::Continue;
    }

    let result = catch_unwind(|| {
        let container = unsafe { &mut *ptr };
        let board = &container.ai;

        for row in 0..15 {
            for col in 0..15 {
                let player = if board.board[row][col] == super::Cell::Occupied(super::Player::Black)
                {
                    Some(super::Player::Black)
                } else if board.board[row][col] == super::Cell::Occupied(super::Player::White) {
                    Some(super::Player::White)
                } else {
                    None
                };

                if let Some(p) = player {
                    let directions = [(1, 0), (0, 1), (1, 1), (1, -1)];
                    for (dr, dc) in &directions {
                        let mut count = 1;
                        let mut r = row as i32 + dr;
                        let mut c = col as i32 + dc;
                        while r >= 0 && r < 15 && c >= 0 && c < 15 {
                            match board.board[r as usize][c as usize] {
                                super::Cell::Occupied(p2) if p2 == p => count += 1,
                                _ => break,
                            }
                            r += dr;
                            c += dc;
                        }
                        r = row as i32 - dr;
                        c = col as i32 - dc;
                        while r >= 0 && r < 15 && c >= 0 && c < 15 {
                            match board.board[r as usize][c as usize] {
                                super::Cell::Occupied(p2) if p2 == p => count += 1,
                                _ => break,
                            }
                            r -= dr;
                            c -= dc;
                        }
                        if count >= 5 {
                            return match p {
                                super::Player::Black => GameResultC::BlackWins,
                                super::Player::White => GameResultC::WhiteWins,
                                _ => GameResultC::Continue,
                            };
                        }
                    }
                }
            }
        }

        let mut empty_count = 0;
        for row in 0..15 {
            for col in 0..15 {
                if board.board[row][col] == super::Cell::Empty {
                    empty_count += 1;
                }
            }
        }

        if empty_count == 0 {
            return GameResultC::Draw;
        }

        GameResultC::Continue
    });

    match result {
        Ok(result) => result,
        Err(_) => GameResultC::Continue,
    }
}
