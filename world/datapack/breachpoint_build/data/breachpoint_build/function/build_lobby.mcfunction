# lobby: a glass-roofed room with team signs and a how-to-play board
fill -1009 62 -9 -991 72 9 minecraft:air
fill -1007 64 -7 -993 64 7 minecraft:polished_andesite
fill -1005 64 -5 -995 64 5 minecraft:smooth_stone
fill -1007 65 -7 -993 69 -7 minecraft:white_concrete
fill -1007 65 7 -993 69 7 minecraft:white_concrete
fill -1007 65 -7 -1007 69 7 minecraft:white_concrete
fill -993 65 -7 -993 69 7 minecraft:white_concrete
fill -1007 70 -7 -993 70 7 minecraft:glass
fill -1007 65 -7 -993 65 -7 minecraft:light_gray_concrete
fill -1004 65 -7 -1002 67 -7 minecraft:red_concrete
setblock -1003 66 -6 minecraft:oak_wall_sign[facing=south]{is_waxed:1b,front_text:{messages:['{"text":"Join","color":"black"}','{"text":"ATTACKERS","color":"dark_red","bold":true,"clickEvent":{"action":"run_command","value":"/bp join attackers"}}','{"text":"(click)","color":"dark_gray"}','{"text":""}']}}
fill -1001 65 -7 -999 67 -7 minecraft:white_wool
setblock -1000 66 -6 minecraft:oak_wall_sign[facing=south]{is_waxed:1b,front_text:{messages:['{"text":"Join","color":"black"}','{"text":"ANY TEAM","color":"dark_gray","bold":true,"clickEvent":{"action":"run_command","value":"/bp join auto"}}','{"text":"(click)","color":"dark_gray"}','{"text":""}']}}
fill -998 65 -7 -996 67 -7 minecraft:light_blue_concrete
setblock -997 66 -6 minecraft:oak_wall_sign[facing=south]{is_waxed:1b,front_text:{messages:['{"text":"Join","color":"black"}','{"text":"DEFENDERS","color":"dark_aqua","bold":true,"clickEvent":{"action":"run_command","value":"/bp join defenders"}}','{"text":"(click)","color":"dark_gray"}','{"text":""}']}}
setblock -1000 68 -6 minecraft:dark_oak_wall_sign[facing=south]{is_waxed:1b,front_text:{messages:['{"text":""}','{"text":"BREACHPOINT","color":"dark_red","bold":true}','{"text":"tactical PvP","color":"dark_gray"}','{"text":""}']}}
setblock -1006 67 2 minecraft:birch_wall_sign[facing=east]{is_waxed:1b,front_text:{messages:['{"text":"HOW TO PLAY","bold":true}','{"text":"Pick a team on"}','{"text":"the signs to"}','{"text":"your right"}']}}
setblock -1006 67 0 minecraft:birch_wall_sign[facing=east]{is_waxed:1b,front_text:{messages:['{"text":"An op starts:","bold":true}','{"text":"/bp start"}','{"text":"dustline"}','{"text":"or foundry"}']}}
setblock -1006 67 -2 minecraft:birch_wall_sign[facing=east]{is_waxed:1b,front_text:{messages:['{"text":"Buy phase:","bold":true}','{"text":"press B to buy"}','{"text":"guns, armor"}','{"text":"and grenades"}']}}
setblock -1006 66 2 minecraft:birch_wall_sign[facing=east]{is_waxed:1b,front_text:{messages:['{"text":"Attackers:","bold":true}','{"text":"plant the"}','{"text":"Breach Charge"}','{"text":"at site A or B"}']}}
setblock -1006 66 0 minecraft:birch_wall_sign[facing=east]{is_waxed:1b,front_text:{messages:['{"text":"Defenders:","bold":true}','{"text":"stop them or"}','{"text":"hold right-click"}','{"text":"on it to defuse"}']}}
setblock -1006 66 -2 minecraft:birch_wall_sign[facing=east]{is_waxed:1b,front_text:{messages:['{"text":"First to 13","bold":true}','{"text":"rounds wins."}','{"text":"Sides swap"}','{"text":"after round 12"}']}}
setblock -994 67 0 minecraft:spruce_wall_sign[facing=west]{is_waxed:1b,front_text:{messages:['{"text":"ARENAS","bold":true}','{"text":"dustline"}','{"text":"foundry"}','{"text":"frostbite"}']}}
setblock -994 66 0 minecraft:spruce_wall_sign[facing=west]{is_waxed:1b,front_text:{messages:['{"text":""}','{"text":"/bp start","color":"dark_gray"}','{"text":"<arena>","color":"dark_gray"}','{"text":""}']}}
execute positioned -1000.5 65 3.5 rotated 180 0 run bp lobby set
setworldspawn -1000 65 3 180
