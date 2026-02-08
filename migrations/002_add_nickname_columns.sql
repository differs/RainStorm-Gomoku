-- Migration: Add nickname columns to player_stats table
-- This adds support for custom nicknames with ad-based verification
-- Run this on existing databases that were created before the nickname feature

-- Add nickname column (VARCHAR(50), nullable)
ALTER TABLE player_stats
ADD COLUMN IF NOT EXISTS nickname VARCHAR(50);

-- Add nickname_set column (BOOLEAN, defaults to FALSE)
-- This tracks whether a player has watched the ad to earn nickname setting rights
ALTER TABLE player_stats
ADD COLUMN IF NOT EXISTS nickname_set BOOLEAN NOT NULL DEFAULT FALSE;

-- Update existing rows to ensure nickname_set is explicitly set
UPDATE player_stats
SET nickname_set = FALSE
WHERE nickname_set IS NULL;

-- Add index on nickname for faster lookups (optional, for future features)
CREATE INDEX IF NOT EXISTS idx_player_stats_nickname
ON player_stats(nickname)
WHERE nickname IS NOT NULL;
