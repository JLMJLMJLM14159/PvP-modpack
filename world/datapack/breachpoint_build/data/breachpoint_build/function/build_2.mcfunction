# chunks are loaded now
function breachpoint_build:build_lobby
function breachpoint_build:build_dustline
function breachpoint_build:build_foundry
forceload remove -1025 -25 -975 25
forceload remove -16 -16 79 79
forceload remove 984 -16 1079 79
tellraw @a {"text":"Breachpoint template world built","color":"green"}
