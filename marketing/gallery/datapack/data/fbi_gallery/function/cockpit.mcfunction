# Cena 2: cabine vista do assento do piloto.
# Origem = bloco de ar acima do piso, entre os dois assentos. O piloto olha para o norte (-Z).
# Uso: execute positioned X Y Z run function fbi_gallery:cockpit

# limpa o volume sem derrubar modulos como itens
gamerule doTileDrops false
fill ~-4 ~-2 ~-5 ~4 ~5 ~5 air
execute positioned ~-6 ~-4 ~-7 run kill @e[type=item,dx=12,dy=12,dz=14]

# --- casco ---
# piso e teto
fill ~-3 ~-1 ~-3 ~3 ~-1 ~4 minecraft:dark_oak_planks
fill ~-3 ~-1 ~-3 ~3 ~-1 ~-3 create:brass_casing
fill ~-3 ~4 ~-2 ~3 ~4 ~4 create:andesite_casing
# paredes laterais com janela
fill ~-3 ~0 ~-2 ~-3 ~3 ~4 create:andesite_casing
fill ~3 ~0 ~-2 ~3 ~3 ~4 create:andesite_casing
fill ~-3 ~2 ~-2 ~-3 ~3 ~0 air
fill ~3 ~2 ~-2 ~3 ~3 ~0 air
# parede traseira
fill ~-3 ~0 ~4 ~3 ~3 ~4 create:andesite_casing
# console dianteiro (dois blocos de altura) e para-brisa
fill ~-2 ~0 ~-2 ~2 ~1 ~-2 create:andesite_casing
fill ~-2 ~2 ~-2 ~2 ~3 ~-2 air
# nariz por fora do para-brisa (abaixo da linha do vidro); x=0 e x=1 em y=1 ficam livres para os conectores
fill ~-3 ~-1 ~-4 ~3 ~1 ~-4 create:industrial_iron_block
fill ~-3 ~0 ~-3 ~3 ~1 ~-3 create:industrial_iron_block
fill ~0 ~1 ~-3 ~1 ~1 ~-3 air

# --- avionica atras do painel ---
setblock ~0 ~1 ~-2 aeronautics_fly_by_instruments:avionics_computer[facing=south]
setblock ~1 ~0 ~-3 aeronautics_fly_by_instruments:attitude_reference_unit[nose=north,up=up]
# fio: conector na face norte do computador -> conector no topo do ARU
setblock ~0 ~1 ~-3 aeronautics_fly_by_instruments:wire_connector[facing=north]{Routes:[{id:[I;301,302,303,304],anchors:[{offset:[I;0,0,0],lane:0},{offset:[I;1,0,0],lane:0}]}]}
setblock ~1 ~1 ~-3 aeronautics_fly_by_instruments:wire_connector[facing=up]{Routes:[{id:[I;301,302,303,304],anchors:[{offset:[I;-1,0,0],lane:0},{offset:[I;0,0,0],lane:0}]}]}

# --- assentos e pedestal ---
setblock ~-1 ~0 ~1 create:brown_seat
setblock ~1 ~0 ~1 create:brown_seat
fill ~0 ~0 ~0 ~0 ~0 ~1 create:brass_casing

# --- painel principal: tres mesas na face sul do console ---
# Mesa de parede vista de frente: coluna 0 fica a direita, linha 0 embaixo; Rotation:2 deixa o modulo em pe.
setblock ~-1 ~1 ~-1 aeronautics_fly_by_instruments:modular_table_base[facing=south]{Modules:[{Type:"attitude_indicator_3x3",Column:0,Row:0,Width:3,Height:3,View:"north",Rotation:0}]}
setblock ~0 ~1 ~-1 aeronautics_fly_by_instruments:modular_table_base[facing=south]{Modules:[{Type:"fms",Column:1,Row:0,Width:2,Height:3,Rotation:2,FmsData:{Id:[I;101,102,103,104],SelectedWaypoint:[I;201,202,203,204],Waypoints:[{Id:[I;201,202,203,204],Name:"Porto",Dimension:"minecraft:overworld",X:0.0d,Y:100.0d,Z:-600.0d},{Id:[I;211,212,213,214],Name:"Base",Dimension:"minecraft:overworld",X:400.0d,Y:80.0d,Z:200.0d}]}},{Type:"switch",Column:0,Row:2,Width:1,Height:1,Rotation:2,Variant:"guarded"},{Type:"button",Column:0,Row:1,Width:1,Height:1,Rotation:2},{Type:"dial",Column:0,Row:0,Width:1,Height:1,Rotation:2}]}
setblock ~1 ~1 ~-1 aeronautics_fly_by_instruments:modular_table_base[facing=south]{Modules:[{Type:"lamp",Column:2,Row:2,Width:1,Height:1,Rotation:2,OutputSource:"lua",LuaLampData:{Lit:1b,Color:"RED",Intensity:15,Blink:"SOLID"}},{Type:"lamp",Column:1,Row:2,Width:1,Height:1,Rotation:2,OutputSource:"gpws",MinimumSeverity:2},{Type:"buzzer",Column:0,Row:2,Width:1,Height:1,Rotation:2,OutputSource:"gpws"},{Type:"lamp_2x1",Column:1,Row:1,Width:2,Height:1,Rotation:2,OutputSource:"lua",LuaLampData:{Lit:1b,Color:"AMBER",Intensity:15,Blink:"SOLID"}},{Type:"lamp",Column:0,Row:1,Width:1,Height:1,Rotation:2,OutputSource:"gpws",MinimumSeverity:3},{Type:"gauge",Column:1,Row:0,Width:2,Height:1,Rotation:2},{Type:"lamp",Column:0,Row:0,Width:1,Height:1,Rotation:2,OutputSource:"gpws",MinimumSeverity:2}]}

# --- pedestal: controles na face de cima ---
setblock ~0 ~1 ~0 aeronautics_fly_by_instruments:modular_table_base[facing=up]{Modules:[{Type:"switch",Column:0,Row:0,Width:1,Height:1},{Type:"switch",Column:1,Row:0,Width:1,Height:1,Variant:"brass"},{Type:"switch",Column:2,Row:0,Width:1,Height:1,Variant:"guarded"},{Type:"button",Column:0,Row:1,Width:1,Height:1,Variant:"mushroom"},{Type:"button",Column:1,Row:1,Width:1,Height:1},{Type:"button",Column:2,Row:1,Width:1,Height:1,Variant:"mushroom"},{Type:"dial",Column:0,Row:2,Width:1,Height:1,Variant:"chicken_head"},{Type:"dial",Column:1,Row:2,Width:1,Height:1},{Type:"dial",Column:2,Row:2,Width:1,Height:1,Variant:"chicken_head"}]}
setblock ~0 ~1 ~1 aeronautics_fly_by_instruments:modular_table_base[facing=up]{Modules:[{Type:"lamp",Column:0,Row:0,Width:1,Height:1,Variant:"jewel",OutputSource:"lua",LuaLampData:{Lit:1b,Color:"AMBER",Intensity:12,Blink:"SOLID"}},{Type:"lamp",Column:2,Row:0,Width:1,Height:1,Variant:"jewel",OutputSource:"gpws",MinimumSeverity:3},{Type:"gauge",Column:0,Row:1,Width:2,Height:1,Variant:"needle"},{Type:"buzzer",Column:2,Row:2,Width:1,Height:1,Variant:"horn",OutputSource:"gpws"}]}

# O conector descarta a rota se o par ainda nao existe quando e colocado: regrava depois que os dois existem.
data merge block ~0 ~1 ~-3 {Routes:[{id:[I;301,302,303,304],anchors:[{offset:[I;0,0,0],lane:0},{offset:[I;1,0,0],lane:0}]}]}
data merge block ~1 ~1 ~-3 {Routes:[{id:[I;301,302,303,304],anchors:[{offset:[I;-1,0,0],lane:0},{offset:[I;0,0,0],lane:0}]}]}
