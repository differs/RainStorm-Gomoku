# Bot Game Hang Bug - Root Cause Analysis

## Summary

When two bots played against each other, games would hang after the first move, preventing subsequent moves from being made.

## Bug Reports

### First Issue: Lock Not Released

**Date**: 2026-02-12

**Logs**:
```
[DEBUG] make_move ENTERED
[DEBUG] make_move: another move in progress, skipping
```

**Root Cause**: In `rainstorm-auto-bot/src/main.rs`, the `making_move` mutex was only released on early return paths, but not at the normal function exit. This caused the lock to be permanently held.

**Code Path**:
```rust
async fn make_move(&mut self) -> Result<()> {
    // 获取锁
    let _locked = {
        let mut guard = self.making_move.lock().unwrap();
        if *guard {
            return Ok(());  // ❌ 锁没释放
        }
        *guard = true;
        true
    };
    
    // ... 执行逻辑 ...
    
    Ok(())  // ❌ 正常结束也没释放锁
}
```

**Fix Applied** (commit `74ba06d`):
```rust
async fn make_move(&mut self) -> Result<()> {
    // 获取锁后立即释放 Mutex，只保留标志位
    let mut guard = self.making_move.lock().unwrap();
    if *guard {
        return Ok(());
    }
    *guard = true;
    drop(guard);  // ✅ 立即释放锁

    // ... 执行逻辑 ...

    // ✅ 函数结束时重置标志位
    *self.making_move.lock().unwrap() = false;
    Ok(())
}
```

---

### Second Issue: Game State Not Reset

**Date**: 2026-02-12

**Logs**:
```
2026-02-12T17:08:03.252077Z  INFO gomoku_bot: Game over! Winner: Some("white")
2026-02-12T17:08:06.314289Z  INFO gomoku_bot: Game state: room=..., status=in_progress
2026-02-12T17:08:06.314339Z  INFO gomoku_bot: It's our turn (move 0), making move...
[DEBUG] make_move ENTERED
[DEBUG] make_move: game is over, skipping  // ❌ 新游戏却被认为是游戏结束
```

**Root Cause**: When a new game started after the previous game ended, the `game_state` was not being reset. The `set_game_over()` flag from the previous game persisted into the new game.

**Code Path** (in `handle_game_state`):
```rust
} else {
    // First game_state received - initialize game
    // ❌ 没有重置 game_state
    self.status = BotStatus::InGame;
    // ...
}
```

**Fix Applied** (commit `82d8049`):
```rust
} else {
    // First game_state received - initialize game
    // ✅ 重置游戏状态
    self.game_state.reset();
    self.engine.reset();

    self.status = BotStatus::InGame;
    // ...
}
```

---

## Related Files

- `rainstorm-auto-bot/src/main.rs` - Main bot implementation
- `rainstorm-auto-bot/src/game_state.rs` - Game state management

## Lessons Learned

1. **RAII Pattern**: When using mutex locks in async code, ensure proper cleanup in all code paths. Using `drop(guard)` immediately after setting a flag is cleaner than holding the guard.

2. **State Reset**: When transitioning between game states (especially from `game_over` back to `in_progress`), always reset all related state to avoid stale flags affecting new games.

3. **Testing**: Race conditions like this are hard to catch in unit tests. Integration tests with multiple bots playing against each other would have caught this earlier.
