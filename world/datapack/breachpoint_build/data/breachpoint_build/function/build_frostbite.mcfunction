# frostbite: clear, floor, walls, cover, sites
fill 2000 58 0 2031 80 31 minecraft:air
fill 2000 58 32 2031 80 63 minecraft:air
fill 2032 58 0 2063 80 31 minecraft:air
fill 2032 58 32 2063 80 63 minecraft:air
fill 2000 64 0 2063 64 63 minecraft:snow_block
fill 2000 65 0 2063 71 0 minecraft:stone_bricks
fill 2000 65 63 2063 71 63 minecraft:stone_bricks
fill 2000 65 0 2000 71 63 minecraft:stone_bricks
fill 2063 65 0 2063 71 63 minecraft:stone_bricks
fill 2024 65 26 2039 69 26 minecraft:spruce_planks
fill 2024 65 37 2039 69 37 minecraft:spruce_planks
fill 2024 65 26 2024 69 37 minecraft:spruce_planks
fill 2039 65 26 2039 69 37 minecraft:spruce_planks
fill 2024 70 26 2039 70 37 minecraft:dark_oak_planks
fill 2030 65 26 2033 67 26 minecraft:air
fill 2030 65 37 2033 67 37 minecraft:air
fill 2024 65 30 2024 67 32 minecraft:air
fill 2039 65 30 2039 67 32 minecraft:air
fill 2026 66 26 2028 67 26 minecraft:air
fill 2035 66 26 2037 67 26 minecraft:air
fill 2026 66 37 2028 67 37 minecraft:air
fill 2035 66 37 2037 67 37 minecraft:air
fill 2018 65 20 2019 69 52 minecraft:spruce_planks
fill 2018 65 30 2019 67 32 minecraft:air
fill 2018 70 20 2019 70 52 minecraft:spruce_slab
fill 2001 65 18 2019 69 19 minecraft:spruce_planks
fill 2007 65 18 2010 67 19 minecraft:air
fill 2044 65 20 2045 69 52 minecraft:spruce_planks
fill 2044 65 40 2045 67 42 minecraft:air
fill 2044 70 20 2045 70 52 minecraft:spruce_slab
fill 2044 65 18 2062 69 19 minecraft:spruce_planks
fill 2052 65 18 2055 67 19 minecraft:air
fill 2042 65 1 2043 69 11 minecraft:spruce_planks
fill 2005 65 26 2006 66 27 minecraft:spruce_log
fill 2012 65 31 2013 65 31 minecraft:packed_ice
fill 2014 65 40 2015 66 41 minecraft:spruce_log
fill 2008 65 44 2009 66 45 minecraft:packed_ice
fill 2050 65 6 2051 66 7 minecraft:spruce_log
fill 2054 65 46 2055 66 47 minecraft:spruce_log
fill 2030 65 46 2031 66 47 minecraft:packed_ice
fill 2036 65 15 2037 66 16 minecraft:spruce_log
fill 2012 65 8 2013 66 9 minecraft:packed_ice
fill 2025 65 14 2026 65 14 minecraft:spruce_log
fill 2028 65 31 2029 65 32 minecraft:packed_ice
fill 2035 65 29 2035 66 30 minecraft:spruce_log
fill 2056 65 9 2060 66 13 minecraft:spruce_planks
setblock 2054 65 9 minecraft:spruce_stairs[facing=east]
setblock 2054 65 10 minecraft:spruce_stairs[facing=east]
setblock 2054 65 11 minecraft:spruce_stairs[facing=east]
setblock 2054 65 12 minecraft:spruce_stairs[facing=east]
setblock 2054 65 13 minecraft:spruce_stairs[facing=east]
setblock 2055 65 9 minecraft:spruce_planks
setblock 2055 66 9 minecraft:spruce_stairs[facing=east]
setblock 2055 65 10 minecraft:spruce_planks
setblock 2055 66 10 minecraft:spruce_stairs[facing=east]
setblock 2055 65 11 minecraft:spruce_planks
setblock 2055 66 11 minecraft:spruce_stairs[facing=east]
setblock 2055 65 12 minecraft:spruce_planks
setblock 2055 66 12 minecraft:spruce_stairs[facing=east]
setblock 2055 65 13 minecraft:spruce_planks
setblock 2055 66 13 minecraft:spruce_stairs[facing=east]
fill 2003 64 22 2015 64 34 minecraft:light_blue_concrete
setblock 2008 64 26 minecraft:white_concrete
setblock 2009 64 26 minecraft:white_concrete
setblock 2010 64 26 minecraft:white_concrete
setblock 2007 64 27 minecraft:white_concrete
setblock 2011 64 27 minecraft:white_concrete
setblock 2007 64 28 minecraft:white_concrete
setblock 2008 64 28 minecraft:white_concrete
setblock 2009 64 28 minecraft:white_concrete
setblock 2010 64 28 minecraft:white_concrete
setblock 2011 64 28 minecraft:white_concrete
setblock 2007 64 29 minecraft:white_concrete
setblock 2011 64 29 minecraft:white_concrete
setblock 2007 64 30 minecraft:white_concrete
setblock 2011 64 30 minecraft:white_concrete
fill 2047 64 3 2060 64 14 minecraft:purple_concrete
setblock 2051 64 6 minecraft:white_concrete
setblock 2052 64 6 minecraft:white_concrete
setblock 2053 64 6 minecraft:white_concrete
setblock 2054 64 6 minecraft:white_concrete
setblock 2051 64 7 minecraft:white_concrete
setblock 2055 64 7 minecraft:white_concrete
setblock 2051 64 8 minecraft:white_concrete
setblock 2052 64 8 minecraft:white_concrete
setblock 2053 64 8 minecraft:white_concrete
setblock 2054 64 8 minecraft:white_concrete
setblock 2051 64 9 minecraft:white_concrete
setblock 2055 64 9 minecraft:white_concrete
setblock 2051 64 10 minecraft:white_concrete
setblock 2052 64 10 minecraft:white_concrete
setblock 2053 64 10 minecraft:white_concrete
setblock 2054 64 10 minecraft:white_concrete
# frostbite: the arena for /bp start
bp arena delete frostbite
bp arena create frostbite
bp arena bounds frostbite 2000 58 0 2063 80 63
bp arena site frostbite A 2003 65 22 2015 68 34
bp arena site frostbite B 2047 65 3 2060 68 14
bp arena buyzone frostbite attackers 2022 65 53 2041 68 62
bp arena buyzone frostbite defenders 2023 65 1 2040 68 9
execute positioned 2028.5 65 58.5 rotated 180 0 run bp arena spawn frostbite attackers
execute positioned 2031.5 65 58.5 rotated 180 0 run bp arena spawn frostbite attackers
execute positioned 2034.5 65 58.5 rotated 180 0 run bp arena spawn frostbite attackers
execute positioned 2029.5 65 60.5 rotated 180 0 run bp arena spawn frostbite attackers
execute positioned 2033.5 65 60.5 rotated 180 0 run bp arena spawn frostbite attackers
execute positioned 2027.5 65 4.5 rotated 0 0 run bp arena spawn frostbite defenders
execute positioned 2030.5 65 4.5 rotated 0 0 run bp arena spawn frostbite defenders
execute positioned 2033.5 65 4.5 rotated 0 0 run bp arena spawn frostbite defenders
execute positioned 2036.5 65 4.5 rotated 0 0 run bp arena spawn frostbite defenders
execute positioned 2031.5 65 6.5 rotated 0 0 run bp arena spawn frostbite defenders
