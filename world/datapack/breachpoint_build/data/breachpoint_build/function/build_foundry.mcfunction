# foundry: clear, floor, walls, cover, sites
fill 1000 58 0 1031 80 31 minecraft:air
fill 1000 58 32 1031 80 63 minecraft:air
fill 1032 58 0 1063 80 31 minecraft:air
fill 1032 58 32 1063 80 63 minecraft:air
fill 1000 64 0 1063 64 63 minecraft:gray_concrete
fill 1000 65 0 1063 71 0 minecraft:gray_concrete
fill 1000 65 63 1063 71 63 minecraft:gray_concrete
fill 1000 65 0 1000 71 63 minecraft:gray_concrete
fill 1063 65 0 1063 71 63 minecraft:gray_concrete
fill 1022 65 24 1041 69 24 minecraft:light_gray_concrete
fill 1022 65 39 1041 69 39 minecraft:light_gray_concrete
fill 1022 65 24 1022 69 39 minecraft:light_gray_concrete
fill 1041 65 24 1041 69 39 minecraft:light_gray_concrete
fill 1022 70 24 1041 70 39 minecraft:cyan_concrete
fill 1025 66 24 1028 67 24 minecraft:glass
fill 1035 66 24 1038 67 24 minecraft:glass
fill 1025 66 39 1028 67 39 minecraft:glass
fill 1035 66 39 1038 67 39 minecraft:glass
fill 1030 65 24 1033 67 24 minecraft:air
fill 1030 65 39 1033 67 39 minecraft:air
fill 1022 65 30 1022 67 33 minecraft:air
fill 1041 65 30 1041 67 33 minecraft:air
fill 1014 65 10 1015 69 53 minecraft:light_gray_concrete
fill 1014 65 16 1015 67 19 minecraft:air
fill 1014 65 30 1015 67 33 minecraft:air
fill 1014 65 44 1015 67 47 minecraft:air
fill 1048 65 10 1049 69 53 minecraft:light_gray_concrete
fill 1048 65 16 1049 67 19 minecraft:air
fill 1048 65 30 1049 67 33 minecraft:air
fill 1048 65 44 1049 67 47 minecraft:air
fill 1014 69 10 1015 69 53 minecraft:cyan_concrete
fill 1048 69 10 1049 69 53 minecraft:cyan_concrete
fill 1028 65 7 1029 66 8 minecraft:smooth_stone
fill 1034 65 12 1035 66 13 minecraft:cyan_terracotta
fill 1036 65 5 1037 65 5 minecraft:smooth_stone
fill 1028 65 55 1029 66 56 minecraft:smooth_stone
fill 1034 65 50 1035 66 51 minecraft:cyan_terracotta
fill 1031 65 58 1032 65 58 minecraft:smooth_stone
fill 1026 65 28 1027 66 29 minecraft:cyan_terracotta
fill 1036 65 34 1037 66 35 minecraft:cyan_terracotta
fill 1019 65 20 1020 66 21 minecraft:smooth_stone
fill 1043 65 42 1044 66 43 minecraft:smooth_stone
fill 1022 65 2 1025 66 5 minecraft:smooth_stone
setblock 1022 65 7 minecraft:stone_brick_stairs[facing=north]
setblock 1023 65 7 minecraft:stone_brick_stairs[facing=north]
setblock 1024 65 7 minecraft:stone_brick_stairs[facing=north]
setblock 1025 65 7 minecraft:stone_brick_stairs[facing=north]
setblock 1022 65 6 minecraft:smooth_stone
setblock 1022 66 6 minecraft:stone_brick_stairs[facing=north]
setblock 1023 65 6 minecraft:smooth_stone
setblock 1023 66 6 minecraft:stone_brick_stairs[facing=north]
setblock 1024 65 6 minecraft:smooth_stone
setblock 1024 66 6 minecraft:stone_brick_stairs[facing=north]
setblock 1025 65 6 minecraft:smooth_stone
setblock 1025 66 6 minecraft:stone_brick_stairs[facing=north]
fill 1026 64 4 1037 64 15 minecraft:yellow_concrete
setblock 1030 64 7 minecraft:black_concrete
setblock 1031 64 7 minecraft:black_concrete
setblock 1032 64 7 minecraft:black_concrete
setblock 1029 64 8 minecraft:black_concrete
setblock 1033 64 8 minecraft:black_concrete
setblock 1029 64 9 minecraft:black_concrete
setblock 1030 64 9 minecraft:black_concrete
setblock 1031 64 9 minecraft:black_concrete
setblock 1032 64 9 minecraft:black_concrete
setblock 1033 64 9 minecraft:black_concrete
setblock 1029 64 10 minecraft:black_concrete
setblock 1033 64 10 minecraft:black_concrete
setblock 1029 64 11 minecraft:black_concrete
setblock 1033 64 11 minecraft:black_concrete
fill 1026 64 48 1037 64 59 minecraft:orange_concrete
setblock 1029 64 51 minecraft:black_concrete
setblock 1030 64 51 minecraft:black_concrete
setblock 1031 64 51 minecraft:black_concrete
setblock 1032 64 51 minecraft:black_concrete
setblock 1029 64 52 minecraft:black_concrete
setblock 1033 64 52 minecraft:black_concrete
setblock 1029 64 53 minecraft:black_concrete
setblock 1030 64 53 minecraft:black_concrete
setblock 1031 64 53 minecraft:black_concrete
setblock 1032 64 53 minecraft:black_concrete
setblock 1029 64 54 minecraft:black_concrete
setblock 1033 64 54 minecraft:black_concrete
setblock 1029 64 55 minecraft:black_concrete
setblock 1030 64 55 minecraft:black_concrete
setblock 1031 64 55 minecraft:black_concrete
setblock 1032 64 55 minecraft:black_concrete
# foundry: the arena for /bp start
bp arena delete foundry
bp arena create foundry
bp arena bounds foundry 1000 58 0 1063 80 63
bp arena site foundry A 1026 65 4 1037 68 15
bp arena site foundry B 1026 65 48 1037 68 59
bp arena buyzone foundry attackers 1001 65 24 1012 68 39
bp arena buyzone foundry defenders 1051 65 24 1062 68 39
execute positioned 1004.5 65 28.5 rotated -90 0 run bp arena spawn foundry attackers
execute positioned 1004.5 65 31.5 rotated -90 0 run bp arena spawn foundry attackers
execute positioned 1004.5 65 34.5 rotated -90 0 run bp arena spawn foundry attackers
execute positioned 1006.5 65 29.5 rotated -90 0 run bp arena spawn foundry attackers
execute positioned 1006.5 65 33.5 rotated -90 0 run bp arena spawn foundry attackers
execute positioned 1059.5 65 28.5 rotated 90 0 run bp arena spawn foundry defenders
execute positioned 1059.5 65 31.5 rotated 90 0 run bp arena spawn foundry defenders
execute positioned 1059.5 65 34.5 rotated 90 0 run bp arena spawn foundry defenders
execute positioned 1057.5 65 29.5 rotated 90 0 run bp arena spawn foundry defenders
execute positioned 1057.5 65 33.5 rotated 90 0 run bp arena spawn foundry defenders
