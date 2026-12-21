# dustline: clear, floor, walls, cover, sites
fill 0 58 0 31 80 31 minecraft:air
fill 0 58 32 31 80 63 minecraft:air
fill 32 58 0 63 80 31 minecraft:air
fill 32 58 32 63 80 63 minecraft:air
fill 0 64 0 63 64 63 minecraft:smooth_sandstone
fill 0 65 0 63 71 0 minecraft:sandstone
fill 0 65 63 63 71 63 minecraft:sandstone
fill 0 65 0 0 71 63 minecraft:sandstone
fill 63 65 0 63 71 63 minecraft:sandstone
fill 20 65 14 21 69 50 minecraft:cut_sandstone
fill 20 65 30 21 67 32 minecraft:air
fill 42 65 14 43 69 50 minecraft:cut_sandstone
fill 42 65 34 43 67 36 minecraft:air
fill 22 65 14 41 69 15 minecraft:cut_sandstone
fill 30 65 14 33 67 15 minecraft:air
fill 22 65 44 41 69 45 minecraft:cut_sandstone
fill 30 65 44 33 67 45 minecraft:air
fill 1 65 24 19 69 25 minecraft:cut_sandstone
fill 8 65 24 11 67 25 minecraft:air
fill 44 65 24 62 69 25 minecraft:cut_sandstone
fill 51 65 24 54 67 25 minecraft:air
fill 20 70 14 21 70 50 minecraft:smooth_sandstone_slab
fill 42 70 14 43 70 50 minecraft:smooth_sandstone_slab
fill 6 65 7 7 66 8 minecraft:chiseled_sandstone
fill 14 65 13 15 66 14 minecraft:orange_terracotta
fill 5 65 16 6 65 16 minecraft:orange_terracotta
fill 48 65 6 49 66 7 minecraft:chiseled_sandstone
fill 56 65 5 57 66 6 minecraft:orange_terracotta
fill 9 65 36 10 66 37 minecraft:orange_terracotta
fill 53 65 40 54 66 41 minecraft:orange_terracotta
fill 26 65 26 27 66 27 minecraft:chiseled_sandstone
fill 36 65 34 37 66 35 minecraft:chiseled_sandstone
fill 28 65 7 29 66 8 minecraft:orange_terracotta
fill 37 65 9 38 65 10 minecraft:chiseled_sandstone
fill 25 65 55 26 66 56 minecraft:orange_terracotta
fill 38 65 53 39 66 54 minecraft:chiseled_sandstone
fill 57 65 14 61 66 18 minecraft:smooth_sandstone
setblock 55 65 14 minecraft:sandstone_stairs[facing=east]
setblock 55 65 15 minecraft:sandstone_stairs[facing=east]
setblock 55 65 16 minecraft:sandstone_stairs[facing=east]
setblock 55 65 17 minecraft:sandstone_stairs[facing=east]
setblock 55 65 18 minecraft:sandstone_stairs[facing=east]
setblock 56 65 14 minecraft:smooth_sandstone
setblock 56 66 14 minecraft:sandstone_stairs[facing=east]
setblock 56 65 15 minecraft:smooth_sandstone
setblock 56 66 15 minecraft:sandstone_stairs[facing=east]
setblock 56 65 16 minecraft:smooth_sandstone
setblock 56 66 16 minecraft:sandstone_stairs[facing=east]
setblock 56 65 17 minecraft:smooth_sandstone
setblock 56 66 17 minecraft:sandstone_stairs[facing=east]
setblock 56 65 18 minecraft:smooth_sandstone
setblock 56 66 18 minecraft:sandstone_stairs[facing=east]
fill 4 64 4 16 64 18 minecraft:red_terracotta
setblock 9 64 9 minecraft:white_terracotta
setblock 10 64 9 minecraft:white_terracotta
setblock 11 64 9 minecraft:white_terracotta
setblock 8 64 10 minecraft:white_terracotta
setblock 12 64 10 minecraft:white_terracotta
setblock 8 64 11 minecraft:white_terracotta
setblock 9 64 11 minecraft:white_terracotta
setblock 10 64 11 minecraft:white_terracotta
setblock 11 64 11 minecraft:white_terracotta
setblock 12 64 11 minecraft:white_terracotta
setblock 8 64 12 minecraft:white_terracotta
setblock 12 64 12 minecraft:white_terracotta
setblock 8 64 13 minecraft:white_terracotta
setblock 12 64 13 minecraft:white_terracotta
fill 47 64 4 59 64 18 minecraft:yellow_terracotta
setblock 51 64 9 minecraft:white_terracotta
setblock 52 64 9 minecraft:white_terracotta
setblock 53 64 9 minecraft:white_terracotta
setblock 54 64 9 minecraft:white_terracotta
setblock 51 64 10 minecraft:white_terracotta
setblock 55 64 10 minecraft:white_terracotta
setblock 51 64 11 minecraft:white_terracotta
setblock 52 64 11 minecraft:white_terracotta
setblock 53 64 11 minecraft:white_terracotta
setblock 54 64 11 minecraft:white_terracotta
setblock 51 64 12 minecraft:white_terracotta
setblock 55 64 12 minecraft:white_terracotta
setblock 51 64 13 minecraft:white_terracotta
setblock 52 64 13 minecraft:white_terracotta
setblock 53 64 13 minecraft:white_terracotta
setblock 54 64 13 minecraft:white_terracotta
# dustline: the arena for /bp start
bp arena delete dustline
bp arena create dustline
bp arena bounds dustline 0 58 0 63 80 63
bp arena site dustline A 4 65 4 16 68 18
bp arena site dustline B 47 65 4 59 68 18
bp arena buyzone dustline attackers 23 65 52 40 68 62
bp arena buyzone dustline defenders 23 65 1 40 68 11
execute positioned 28.5 65 58.5 rotated 180 0 run bp arena spawn dustline attackers
execute positioned 31.5 65 58.5 rotated 180 0 run bp arena spawn dustline attackers
execute positioned 34.5 65 58.5 rotated 180 0 run bp arena spawn dustline attackers
execute positioned 29.5 65 60.5 rotated 180 0 run bp arena spawn dustline attackers
execute positioned 33.5 65 60.5 rotated 180 0 run bp arena spawn dustline attackers
execute positioned 27.5 65 3.5 rotated 0 0 run bp arena spawn dustline defenders
execute positioned 30.5 65 3.5 rotated 0 0 run bp arena spawn dustline defenders
execute positioned 33.5 65 3.5 rotated 0 0 run bp arena spawn dustline defenders
execute positioned 36.5 65 3.5 rotated 0 0 run bp arena spawn dustline defenders
execute positioned 31.5 65 5.5 rotated 0 0 run bp arena spawn dustline defenders
