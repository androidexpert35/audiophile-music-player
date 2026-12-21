cmake_minimum_required(VERSION 3.22)
project(audiophile_native_core_tests LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_executable(audiophile_native_core_tests
    native_core_tests.cpp
    ../pcm_wire_formatter.cpp
    ../usb_playback_state.cpp
    ../usb_timing_history.cpp
    ../dop_formatter.cpp
    ../native_dsd_formatter.cpp
    ../spsc_ring_buffer.cpp
)

target_include_directories(audiophile_native_core_tests PRIVATE ..)
target_include_directories(audiophile_native_core_tests PRIVATE include)
add_executable(adaptive_restoration_test adaptive_restoration_test.cpp)
add_executable(quality_analyzer_test
    quality_analyzer_test.cpp
    ../quality_analyzer.cpp
)
target_include_directories(quality_analyzer_test PRIVATE ..)

option(AUDIPHILE_ENABLE_SANITIZERS "Enable host address/undefined sanitizers" ON)
enable_testing()
foreach(test_target IN ITEMS audiophile_native_core_tests adaptive_restoration_test quality_analyzer_test)
    target_compile_options(${test_target} PRIVATE
        -Wall -Wextra -Werror -pedantic -UNDEBUG
    )

    if(AUDIPHILE_ENABLE_SANITIZERS AND CMAKE_CXX_COMPILER_ID MATCHES "Clang|GNU")
        target_compile_options(${test_target} PRIVATE
            -fsanitize=address,undefined
            -fno-omit-frame-pointer
        )
        target_link_options(${test_target} PRIVATE
            -fsanitize=address,undefined
        )
    endif()

    add_test(NAME ${test_target} COMMAND ${test_target})
endforeach()
