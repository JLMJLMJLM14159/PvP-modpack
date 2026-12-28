# Builds the template world. Run once: /function breachpoint_build:build
gamerule doDaylightCycle false
gamerule doWeatherCycle false
gamerule doMobSpawning false
gamerule keepInventory false
gamerule announceAdvancements false
gamerule spawnRadius 0
difficulty normal
defaultgamemode adventure
time set 6000
weather clear
forceload add -1025 -25 -975 25
forceload add -16 -16 79 79
forceload add 984 -16 1079 79
forceload add 1984 -16 2079 79
schedule function breachpoint_build:build_2 40t
