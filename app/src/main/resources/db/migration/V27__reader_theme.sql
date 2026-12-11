-- Day or night colours for a signed-in reader (light text on a dark page at night).
-- NULL means "follow the device's light/dark setting", the default, so a reader who
-- never chooses gets their device's mode and the default can move without a data
-- migration. 'light' or 'dark' fixes it. A signed-out reader never reaches this
-- column and always gets the day page, as with the book look (V19).
ALTER TABLE user_preferences
    ADD COLUMN reader_theme VARCHAR(10) NULL;    -- NULL (follow the device) | 'light' | 'dark'
