cmake_minimum_required(VERSION 3.22.1)

project(auralarc_audio LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(
        auralarc_audio
        SHARED
        engine/engine_jni.cpp
)

find_library(log-lib log)

target_link_libraries(
        auralarc_audio
        ${log-lib}
)

target_link_options(
        auralarc_audio
        PRIVATE
        "-Wl,-z,max-page-size=16384"
)