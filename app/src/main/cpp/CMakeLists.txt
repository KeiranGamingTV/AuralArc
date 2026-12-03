cmake_minimum_required(VERSION 3.22.1)

project(auralarc_audio LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

set(DR_LOCAL_DIR ${CMAKE_CURRENT_SOURCE_DIR}/third_party)
set(DR_DOWNLOAD_DIR ${CMAKE_BINARY_DIR}/third_party)

function(auralarc_fetch_header name url hash)
    if(EXISTS ${DR_LOCAL_DIR}/${name})
        return()
    endif()

    if(EXISTS ${DR_DOWNLOAD_DIR}/${name})
        return()
    endif()

    file(MAKE_DIRECTORY ${DR_DOWNLOAD_DIR})

    file(
        DOWNLOAD
        ${url}
        ${DR_DOWNLOAD_DIR}/${name}
        EXPECTED_HASH SHA256=${hash}
        TLS_VERIFY ON
        STATUS download_status
    )

    list(GET download_status 0 download_code)

    if(NOT download_code EQUAL 0)
        file(REMOVE ${DR_DOWNLOAD_DIR}/${name})
        message(FATAL_ERROR "Could not download ${name} from ${url}. Download it manually and place it in ${DR_LOCAL_DIR}")
    endif()
endfunction()

auralarc_fetch_header(
    dr_flac.h
    https://raw.githubusercontent.com/mackron/dr_libs/flac-0.13.4/dr_flac.h
    b8078eeb5d523502eb7964508cd7ec8450bc79d383bec90aa17fd9e2fefd9c24
)

auralarc_fetch_header(
    dr_wav.h
    https://raw.githubusercontent.com/mackron/dr_libs/wav-0.14.6/dr_wav.h
    fad60f1e360d6de726efc1b9a7985610c89c551719e3f110e8b992f0e1f308cd
)

add_library(
    auralarc_audio
    SHARED
    engine/engine_jni.cpp
    engine/decoder.cpp
    engine/flac_decoder.cpp
    engine/wav_decoder.cpp
    engine/aiff_decoder.cpp
    engine/md5.cpp
    engine/dr_impl.cpp
    engine/resampler.cpp
    engine/resampler_check.cpp
)

target_include_directories(
    auralarc_audio
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}/engine
    ${DR_LOCAL_DIR}
    ${DR_DOWNLOAD_DIR}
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
