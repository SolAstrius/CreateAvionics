--[[-
CC: Tweaked globals used in the examples.

@module _G
]]

-- Only here so illuaminate can highlight the Lua in the guides. Not shipped.

--- Pause for `time` seconds.
function sleep(time) end

--- Find and wrap peripherals attached to the computer.
peripheral = {}

--- Find a peripheral of a given type.
function peripheral.find(type) end

--- Wrap a peripheral by name.
function peripheral.wrap(name) end

--- The CC: Tweaked `os` API.
os = {}

--- Pull an event from the queue, optionally filtered by name.
function os.pullEvent(filter) end

--- Pull an event from the queue, ignoring `terminate` filtering.
function os.pullEventRaw(filter) end

--- Start a timer; returns the timer id.
function os.startTimer(seconds) end

--- Run functions side by side as coroutines.
parallel = {}

--- Run all functions until each finishes.
function parallel.waitForAll(...) end

--- Run all functions until any finishes.
function parallel.waitForAny(...) end
