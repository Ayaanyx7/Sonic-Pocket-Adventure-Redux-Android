cmake_minimum_required(VERSION 3.25)

project(SonicPocket LANGUAGES C CXX)

if(MSVC)
    # Link the C/C++ runtime into the program (and SDL) instead of depending on the Visual C++
    # Redistributable, so it starts on a PC that doesn't have it (else: "VCRUNTIME140.dll not found").
    set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")
endif()

if(WIN32)
    enable_language(RC)   # the program's icon is a resource (assets/icon/sonic-pocket.rc)
endif()

# ---------------------------------------------------------------------------
# NGPC machine: MAME-derived TLCS-900/H CPU, K2GE video and T6W28 sound, a Z80
# core and a high-level BIOS. Builds without the cartridge.

add_library(tlcs900 STATIC
    src/cpu/tlcs900/tlcs900.cpp
)
target_include_directories(tlcs900 PUBLIC src)
target_compile_features(tlcs900 PUBLIC cxx_std_20)

add_library(z80core STATIC
    third_party/z80/z80.c
)
target_include_directories(z80core PUBLIC third_party/z80)

add_library(ngpc STATIC
    src/ngpc/ngpc_cpu.cpp
    src/ngpc/k2ge.cpp
    src/ngpc/k2ge_render.cpp
    src/ngpc/k2ge_interp.cpp
    src/ngpc/level_map.cpp
    src/ngpc/machine.cpp
    src/ngpc/sprite_trace.cpp
    src/ngpc/wide_levels.cpp
    src/ngpc/wide_sprites.cpp
    src/ngpc/drop_dash.cpp
    src/ngpc/hook_call.cpp
    src/ngpc/option_screen.cpp
    src/ngpc/t6w28.cpp
    src/common/png.cpp
    src/common/cartridge.cpp
)
target_include_directories(ngpc PUBLIC src)
target_link_libraries(ngpc PUBLIC tlcs900 z80core)

if(NOT ANDROID)
# Headless interpreter runs, screenshots and RAM dumps.
add_executable(ngpc-run src/apps/ngpc_run.cpp)
target_link_libraries(ngpc-run PRIVATE ngpc)

# Checks that need no cartridge: `ctest --test-dir <build> -C Release`.
enable_testing()
add_executable(cartridge-test tests/cartridge_test.cpp)
target_link_libraries(cartridge-test PRIVATE ngpc)
add_test(NAME cartridge COMMAND cartridge-test)
add_executable(wide-view-test tests/wide_view_test.cpp)
target_link_libraries(wide-view-test PRIVATE ngpc)
add_test(NAME wide_view COMMAND wide-view-test)

# The static recompiler itself.
add_executable(spa-recomp
    src/recomp/main.cpp
    src/recomp/decoder.cpp
)
target_link_libraries(spa-recomp PRIVATE tlcs900)

if(MSVC)
    target_compile_options(tlcs900 PRIVATE /W3)
    target_compile_options(ngpc PRIVATE /W4 /permissive-)
    target_compile_options(ngpc-run PRIVATE /W4 /permissive-)
    target_compile_options(cartridge-test PRIVATE /W4 /permissive-)
    target_compile_options(wide-view-test PRIVATE /W4 /permissive-)
endif()

# ---------------------------------------------------------------------------
endif()
# The recompiled game. Generated at build time from the user's cartridge.

set(SPA_ROM "" CACHE FILEPATH "Sonic Pocket Adventure cartridge image used to generate the recompiled code")
set(SPA_LISTING "" CACHE FILEPATH "Optional listing_instructions.txt for disassembly comments in generated code")
option(SPA_PLAYER "Build the sonic-pocket player without a cartridge: it holds none of the game and interprets the cartridge it is given when it runs. This is the build to hand out. Ignored when SPA_ROM is set, which builds the player with the recompiled game in it." OFF)

if(SPA_ROM)
    set(SPA_GENERATED_DIR ${CMAKE_BINARY_DIR}/generated)
    set(SPA_GENERATED_SOURCES ${SPA_GENERATED_DIR}/dispatch.cpp)
    foreach(shard RANGE 0 31)

set(SPA_PREGENERATED_DIR "" CACHE PATH "")
set(SPA_PREBUILT_LIB "" CACHE FILEPATH "")
# (See full script content in repository workflow documentation)
