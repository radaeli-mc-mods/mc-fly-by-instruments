-- Exemplo pratico (v0.5.0-beta.2): Cockpit interativo com CC:Tweaked
-- Controla Lamp Modules no modo "lua" e reage a Switch, Pushbutton, Dial Knob
-- e transicoes de alerta do Avionics Computer via eventos (sem polling).
--
-- Preparacao no jogo:
-- 1. Conecte o computador a uma Modular Table (diretamente ou via Wired Modem).
-- 2. Instale ao menos uma Lamp Module e selecione a indicacao "Lua" na tela da lampada
--    (ou role com a Create Wrench ate "Lua").
-- 3. Instale modulos de Switch, Button e/ou Dial Knob na mesa.

local PATTERNS = {
    { label = "AMBER SOLID", color = "amber", blink = "solid" },
    { label = "AMBER SLOW",  color = "amber", blink = "slow"  },
    { label = "RED FAST",    color = "red",   blink = "fast"  },
    { label = "RED SOLID",   color = "red",   blink = "solid" },
    { label = "OFF",         lit   = false },
}

local patternIndex = 1
local brightness = 15
local armed = true

local function findTables()
    local tables = {}
    for _, side in ipairs(peripheral.getNames()) do
        if peripheral.getType(side) == "modular_table" then
            tables[side] = peripheral.wrap(side)
        end
    end
    return tables
end

local function luaLamps(tables)
    local lamps = {}
    for side, panel in pairs(tables) do
        for _, m in ipairs(panel.getModules()) do
            if m.type == "lamp" or m.type == "lamp_2x1" then
                local state = panel.getLampState(m.column, m.row)
                if state.indication == "lua" then
                    lamps[#lamps + 1] = { side = side, panel = panel, col = m.column, row = m.row }
                end
            end
        end
    end
    return lamps
end

local function applyToLuaLamps(tables)
    local lamps = luaLamps(tables)
    local pattern = PATTERNS[patternIndex]
    for _, lamp in ipairs(lamps) do
        if not armed or pattern.lit == false or brightness <= 0 then
            lamp.panel.clearLampState(lamp.col, lamp.row)
        else
            lamp.panel.setLampState(lamp.col, lamp.row, true, pattern.color, pattern.blink, brightness)
        end
    end
    return #lamps
end

local tables = findTables()
if next(tables) == nil then
    error("Nenhuma Modular Table conectada ao computador.", 0)
end

print("=== Interactive Cockpit Controller ===")
for side, panel in pairs(tables) do
    local inputs = panel.getInputs()
    print(("Mesa '%s': %d input(s) instalados"):format(side, #inputs))
    for _, input in ipairs(inputs) do
        local current = input.value ~= nil and (input.value .. "/" .. input.maxSteps) or tostring(input.state)
        print(("  - %s (%d,%d) [%s] = %s"):format(input.type, input.column, input.row, input.mode, current))
    end
end

local count = applyToLuaLamps(tables)
print(("Lampadas em modo Lua ativas: %d (Ctrl+T para encerrar)"):format(count))

local ok, err = pcall(function()
    while true do
        local ev, p1, p2, p3, p4, p5 = os.pullEvent()
        if ev == "modular_table_switch_toggled" then
            local side, col, row, state = p1, p2, p3, p4
            armed = state
            applyToLuaLamps(tables)
            print(("[SWITCH] %s (%d,%d) -> %s"):format(side, col, row, state and "ON" or "OFF"))

        elseif ev == "modular_table_button_pressed" then
            local side, col, row = p1, p2, p3
            armed = true
            patternIndex = (patternIndex % #PATTERNS) + 1
            applyToLuaLamps(tables)
            print(("[BUTTON] %s (%d,%d) -> padrao %s"):format(side, col, row, PATTERNS[patternIndex].label))

        elseif ev == "modular_table_dial_changed" then
            local side, col, row, value, maxSteps = p1, p2, p3, p4, p5
            brightness = math.floor((value / math.max(1, maxSteps)) * 15 + 0.5)
            applyToLuaLamps(tables)
            print(("[DIAL] %s (%d,%d) -> %d/%d (brilho %d/15)"):format(side, col, row, value, maxSteps, brightness))

        elseif ev == "modular_table_changed" then
            tables = findTables()
            applyToLuaLamps(tables)
            print(("[PANEL] Modulo atualizado (%s)"):format(tostring(p2)))

        elseif ev == "gpws_state_changed" then
            local side, prevState, currState = p1, p2, p3
            print(("[GPWS] %s estado: %s -> %s"):format(side, prevState, currState))
            if currState == "warning" then
                patternIndex = 3 -- RED FAST
                armed = true
                applyToLuaLamps(tables)
            elseif currState == "caution" then
                patternIndex = 2 -- AMBER SLOW
                armed = true
                applyToLuaLamps(tables)
            end

        elseif ev == "gpws_alert_changed" then
            local side, fn, prevSev, currSev = p1, p2, p3, p4
            print(("[GPWS] %s funcao '%s': %s -> %s"):format(side, fn, prevSev, currSev))
        end
    end
end)

for _, panel in pairs(findTables()) do
    for _, m in ipairs(panel.getModules()) do
        if m.type == "lamp" or m.type == "lamp_2x1" then
            pcall(panel.clearLampState, m.column, m.row)
        end
    end
end
if not ok then error(err, 0) end
