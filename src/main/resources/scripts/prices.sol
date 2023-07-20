// SPDX-License-Identifier: GPL-3.0-or-later
pragma solidity >=0.5.0;
pragma experimental ABIEncoderV2;

interface QUOTER {
    function quoteExactInput(bytes memory path, uint256 amountIn)
    external
    returns (
        uint256 amountOut,
        uint160[] memory sqrtPriceX96AfterList,
        uint32[] memory initializedTicksCrossedList,
        uint256 gasEstimate
    );
    function quoteExactOutput(bytes memory path, uint256 amountOut)
    external
    returns (
        uint256 amountIn,
        uint160[] memory sqrtPriceX96AfterList,
        uint32[] memory initializedTicksCrossedList,
        uint256 gasEstimate
    );
}

contract Prices {
    struct Call {
        address quoter;
        bytes path;
        uint256 amount;
        bool input;
    }

    function gas() public view returns (uint256){
        return gasleft();
    }

    function aggregate(Call[] memory calls) public returns (uint256[] memory returnData) {
        returnData = new uint256[](calls.length);
        for (uint256 i = 0; i < calls.length; i++) {
            uint256 retAmount;
            if (calls[i].input) {
                try QUOTER(calls[i].quoter).quoteExactInput{gas: 500000}(calls[i].path, calls[i].amount) returns (uint256 amount,
                    uint160[] memory,
                    uint32[] memory,
                    uint256) {
                    retAmount = amount;
                } catch {
                    retAmount = 0;
                }
            }else {
                try QUOTER(calls[i].quoter).quoteExactOutput{gas: 500000}(calls[i].path, calls[i].amount) returns (uint256 amount,
                    uint160[] memory,
                    uint32[] memory,
                    uint256) {
                    retAmount = amount;
                } catch {
                    retAmount = 0;
                }
            }

            returnData[i] = retAmount;
        }
    }
}