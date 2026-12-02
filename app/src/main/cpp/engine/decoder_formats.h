#pragma once

#include <memory>
#include <string>

#include "decoder.h"
#include "fd_reader.h"

namespace auralarc {

std::unique_ptr<Decoder> openFlac(std::unique_ptr<FdReader> reader, std::string &error);

std::unique_ptr<Decoder> openWav(std::unique_ptr<FdReader> reader, std::string &error);

std::unique_ptr<Decoder> openAiff(std::unique_ptr<FdReader> reader, std::string &error);

}
