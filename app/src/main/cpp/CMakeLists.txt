cmake_minimum_required(VERSION 3.22)
project(videodesk_fingerprint LANGUAGES C CXX)
include(FetchContent)
# Pinned official v1.6.2 source. No runtime network access.
FetchContent_Declare(chromaprint_upstream
    GIT_REPOSITORY https://github.com/acoustid/chromaprint.git
    GIT_TAG 3b38c100022bdfb49be7797c4828a476f1621d55
    GIT_PROGRESS FALSE
)
FetchContent_GetProperties(chromaprint_upstream)
if(NOT chromaprint_upstream_POPULATED)
    FetchContent_Populate(chromaprint_upstream)
endif()
set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)
set(BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(USE_INTERNAL_AVRESAMPLE OFF CACHE BOOL "" FORCE)
set(FFT_LIB kissfft CACHE STRING "" FORCE)
set(KISSFFT_ROOT "${chromaprint_upstream_SOURCE_DIR}/src/3rdparty/kissfft" CACHE PATH "" FORCE)
# Explicit source path avoids Android toolchain root-path re-mapping.
if(NOT EXISTS "${KISSFFT_ROOT}/kiss_fftr.c" OR NOT EXISTS "${KISSFFT_ROOT}/kiss_fftr.h")
    message(FATAL_ERROR "Pinned bundled KissFFT sources are missing")
endif()
set(KISSFFT_SOURCE_DIR "${KISSFFT_ROOT}" CACHE PATH "" FORCE)
# All input is already decoded 11025 Hz mono PCM. Avoid linking another FFmpeg.
set(CMAKE_DISABLE_FIND_PACKAGE_FFmpeg TRUE)
add_subdirectory("${chromaprint_upstream_SOURCE_DIR}" "${chromaprint_upstream_BINARY_DIR}" EXCLUDE_FROM_ALL)
# Android's loader expects unversioned shared-object filenames.
set_property(TARGET chromaprint PROPERTY VERSION)
set_property(TARGET chromaprint PROPERTY SOVERSION)
add_library(vd_chromaprint SHARED vd_chromaprint.cpp)
target_compile_features(vd_chromaprint PRIVATE cxx_std_14)
target_include_directories(vd_chromaprint PRIVATE "${chromaprint_upstream_SOURCE_DIR}/src")
target_link_libraries(vd_chromaprint PRIVATE chromaprint)
